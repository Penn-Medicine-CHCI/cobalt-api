package com.cobaltplatform.api.web.resource;

import com.cobaltplatform.api.Configuration;
import com.cobaltplatform.api.context.CurrentContext;
import com.cobaltplatform.api.model.db.Account;
import com.cobaltplatform.api.model.db.Institution.InstitutionId;
import com.cobaltplatform.api.model.db.Role.RoleId;
import com.cobaltplatform.api.model.security.AccessTokenStatus;
import com.cobaltplatform.api.service.AuthorizationService;
import com.cobaltplatform.api.util.JsonMapper;
import com.cobaltplatform.api.util.LinkGenerator;
import com.cobaltplatform.api.util.Normalizer;
import com.cobaltplatform.api.util.db.DatabaseProvider;
import com.cobaltplatform.api.web.filter.AuthorizationFilter;
import com.cobaltplatform.api.web.request.RequestBodyParser;
import com.lokalized.Strings;
import com.pyranid.Database;
import com.soklet.web.HttpMethod;
import com.soklet.web.request.RequestContext;
import com.soklet.web.routing.DefaultRouteMatcher;
import com.soklet.web.routing.Route;

import javax.inject.Inject;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.mockito.Mockito.*;

/** Public constructor injection with synthetic sessions and no application startup or external services. */
public final class AuthorizationTestSupport {
	private AuthorizationTestSupport() {}

	public static Account account(RoleId role) {
		Account account = new Account();
		account.setAccountId(UUID.randomUUID());
		account.setRoleId(role);
		account.setInstitutionId(InstitutionId.COBALT);
		account.setAccountCapabilityTypeIdsAsString("[]");
		account.setEmailAddress("synthetic@example.invalid");
		account.setLocale(Locale.US);
		account.setTimeZone(ZoneId.of("UTC"));
		return account;
	}

	public static class Fixture {
		public Account account = AuthorizationTestSupport.account(RoleId.PATIENT);
		public final CurrentContext context = mock(CurrentContext.class);
		public final Map<Class<?>, Object> dependencies = new HashMap<>();
		public final JsonMapper mapper = new JsonMapper();

		public Fixture() {
			when(context.getAccount()).thenAnswer(call -> Optional.ofNullable(account));
			when(context.getInstitutionId()).thenAnswer(call -> account == null ? InstitutionId.COBALT : account.getInstitutionId());
			when(context.getAccessTokenStatus()).thenReturn(Optional.of(AccessTokenStatus.FULLY_ACTIVE));
			when(context.getLocale()).thenReturn(Locale.US);
			when(context.getTimeZone()).thenReturn(ZoneId.of("UTC"));
			dependencies.put(CurrentContext.class, context);
			dependencies.put(JsonMapper.class, mapper);
			dependencies.put(RequestBodyParser.class, new RequestBodyParser(mapper));
			dependencies.put(Normalizer.class, new Normalizer());
			Strings strings = dependency(Strings.class);
			when(strings.get(anyString())).thenAnswer(call -> call.getArgument(0));
			when(strings.get(anyString(), anyMap())).thenAnswer(call -> call.getArgument(0));
			useDatabase(dependency(Database.class));
			real(com.cobaltplatform.api.util.Formatter.class);
			real(AuthorizationService.class);
		}

		public void useDatabase(Database database) {
			dependencies.put(Database.class, database);
			dependencies.put(DatabaseProvider.class, new DatabaseProvider(database, database));
		}

		@SuppressWarnings("unchecked")
		public <T> T dependency(Class<T> type) {
			return (T) dependencies.computeIfAbsent(type, key -> mock(type));
		}

		public <T> T real(Class<T> type) {
			T instance = construct(type);
			dependencies.put(type, instance);
			return instance;
		}

		public <T> T construct(Class<T> type) {
			try {
				Constructor<?> constructor = Arrays.stream(type.getConstructors())
						.filter(c -> c.isAnnotationPresent(Inject.class)).findFirst()
						.orElseGet(() -> Arrays.stream(type.getConstructors())
								.min(Comparator.comparingInt(Constructor::getParameterCount)).orElseThrow());
				Type[] types = constructor.getGenericParameterTypes();
				Object[] arguments = new Object[types.length];
				for (int i = 0; i < types.length; i++) {
					if (types[i] instanceof ParameterizedType p && p.getRawType() == javax.inject.Provider.class) {
						Class<?> suppliedType = (Class<?>) p.getActualTypeArguments()[0];
						arguments[i] = (javax.inject.Provider<?>) () -> dependency(suppliedType);
					} else {
						arguments[i] = dependency((Class<?>) types[i]);
					}
				}
				return type.cast(constructor.newInstance(arguments));
			} catch (ReflectiveOperationException e) {
				throw new RuntimeException(e);
			}
		}

		/** Executes real routing and authorization before invoking the public resource method. */
		public Object call(Object resource, Class<?> resourceType, String name,
				HttpMethod verb, String path, Object... arguments) throws Exception {
			Method method = Arrays.stream(resourceType.getMethods())
					.filter(m -> m.getName().equals(name) && m.getParameterCount() == arguments.length)
					.findFirst().orElseThrow();
			Route route = new DefaultRouteMatcher(Set.of(method)).match(verb, path).orElseThrow();
			HttpServletRequest request = mock(HttpServletRequest.class);
			when(request.getMethod()).thenReturn(verb.name());
			when(request.getRequestURI()).thenReturn(path);
			RequestContext requestContext = mock(RequestContext.class);
			when(requestContext.route()).thenReturn(Optional.of(route));
			AuthorizationFilter filter = new AuthorizationFilter(() -> context, () -> requestContext,
					() -> dependency(Configuration.class), () -> dependency(LinkGenerator.class));
			Object[] result = new Object[1];
			filter.doFilter(request, mock(HttpServletResponse.class), (req, res) -> {
				try {
					result[0] = method.invoke(resource, arguments);
				} catch (InvocationTargetException e) {
					if (e.getCause() instanceof RuntimeException runtime) throw runtime;
					throw new ServletException(e.getCause());
				} catch (IllegalAccessException e) {
					throw new ServletException(e);
				}
			});
			return result[0];
		}
	}
}
