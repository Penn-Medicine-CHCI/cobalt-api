package com.cobaltplatform.api.web.resource;

import com.cobaltplatform.api.Configuration;
import com.cobaltplatform.api.cache.Cache;
import com.cobaltplatform.api.integration.acuity.AcuitySchedulingCache;
import com.cobaltplatform.api.integration.epic.EpicSyncManager;
import com.cobaltplatform.api.model.db.Provider;
import com.cobaltplatform.api.model.db.Institution.InstitutionId;
import com.cobaltplatform.api.model.db.Role.RoleId;
import com.cobaltplatform.api.service.ProviderService;
import com.cobaltplatform.api.service.Way2HealthService;
import com.soklet.web.HttpMethod;
import com.soklet.web.exception.AuthenticationException;
import com.soklet.web.exception.AuthorizationException;
import com.soklet.web.exception.NotFoundException;
import com.soklet.web.response.ApiResponse;
import com.soklet.web.routing.DefaultRouteMatcher;
import org.junit.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.cobaltplatform.api.web.resource.AuthorizationTestSupport.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class SystemResourceAuthorizationTests {
	private static final class Operation {
		final String method;
		final HttpMethod verb;
		final String path;
		final Object[] arguments;

		Operation(String method, HttpMethod verb, String path, Object... arguments) {
			this.method = method;
			this.verb = verb;
			this.path = path;
			this.arguments = arguments;
		}
	}
	private List<Operation> operations() {
		return List.of(
				new Operation("localCache", HttpMethod.GET, "/system/local-cache"),
				new Operation("distributedCache", HttpMethod.GET, "/system/distributed-cache"),
				new Operation("invalidateLocalCache", HttpMethod.PUT, "/system/local-cache/invalidate"),
				new Operation("invalidateDistributedCache", HttpMethod.PUT, "/system/distributed-cache/invalidate"),
				new Operation("acuitySchedulingCacheAvailabilityClasses", HttpMethod.GET, "/system/acuity-scheduling-cache/availability-classes"),
				new Operation("invalidateAcuitySchedulingCacheAvailabilityClasses", HttpMethod.PUT, "/system/acuity-scheduling-cache/availability-classes/invalidate"),
				new Operation("acuitySchedulingCacheAvailabilityTimes", HttpMethod.GET, "/system/acuity-scheduling-cache/availability-times"),
				new Operation("invalidateAcuitySchedulingCacheAvailabilityTimes", HttpMethod.PUT, "/system/acuity-scheduling-cache/availability-times/invalidate"),
				new Operation("acuityCallFrequencyHistogram", HttpMethod.GET, "/system/acuity-scheduling/call-frequency-histogram"),
				new Operation("epicSyncProvider", HttpMethod.POST, "/system/epic/sync-provider", UUID.randomUUID(), LocalDate.now()),
				new Operation("testException", HttpMethod.POST, "/system/test-exception"),
				new Operation("resetWay2HealthIncidents", HttpMethod.POST, "/system/reset-way2health-incidents"),
				new Operation("syncProviderAvailability", HttpMethod.POST, "/system/sync-provider-availability", UUID.randomUUID(), Optional.empty(), Optional.empty()),
				new Operation("syncPastProviderAvailability", HttpMethod.POST, "/system/sync-past-provider-availability", Optional.empty(), Optional.empty()));
	}

	@Test
	public void maintenanceRejectsSignedOutAndNonAdministratorRequestsBeforeSideEffects() throws Exception {
		for (Operation operation : operations()) {
			for (RoleId role : new RoleId[]{null, RoleId.PATIENT, RoleId.PROVIDER, RoleId.MHIC}) {
				Fixture f = new Fixture();
				f.account = role == null ? null : account(role);
				SystemResource resource = f.construct(SystemResource.class);
				if (role == null)
					assertThrows(AuthenticationException.class, () -> invoke(f, resource, operation));
				else
					assertThrows(AuthorizationException.class, () -> invoke(f, resource, operation));
				verifyNoInteractions(f.dependency(Cache.class), f.dependency(AcuitySchedulingCache.class),
						f.dependency(EpicSyncManager.class), f.dependency(Way2HealthService.class));
			}
		}
	}

	@Test
	public void administratorsCanInvalidateCaches() throws Exception {
		for (Operation operation : operations().stream().filter(it -> it.method.startsWith("invalidate")).toList()) {
			Fixture f = new Fixture();
			f.account.setRoleId(RoleId.ADMINISTRATOR);
			ApiResponse response = (ApiResponse) invoke(f, f.construct(SystemResource.class), operation);
			assertEquals(204, response.status());
			if (operation.method.contains("Acuity")) {
				if (operation.method.contains("Classes")) verify(f.dependency(AcuitySchedulingCache.class)).invalidateAvailabilityClassesCache();
				else verify(f.dependency(AcuitySchedulingCache.class)).invalidateAvailabilityTimesCache();
			} else verify(f.dependency(Cache.class)).invalidateAll();
		}
	}

	@Test
	public void providerSyncRequiresPostAndAnAdministratorAtTheProvidersInstitution() throws Exception {
		DefaultRouteMatcher routes = new DefaultRouteMatcher();
		assertTrue(routes.match(HttpMethod.GET, "/system/epic/sync-provider").isEmpty());
		for (InstitutionId institutionId : new InstitutionId[]{InstitutionId.COBALT, InstitutionId.COBALT_IC}) {
			Fixture f = new Fixture();
			f.account.setRoleId(RoleId.ADMINISTRATOR);
			UUID providerId = UUID.randomUUID();
			Provider provider = new Provider();
			provider.setProviderId(providerId);
			provider.setInstitutionId(institutionId);
			when(f.dependency(ProviderService.class).findProviderById(providerId)).thenReturn(Optional.of(provider));
			Operation sync = new Operation("epicSyncProvider", HttpMethod.POST, "/system/epic/sync-provider", providerId, LocalDate.now());
			if (institutionId == InstitutionId.COBALT) {
				invoke(f, f.construct(SystemResource.class), sync);
				verify(f.dependency(EpicSyncManager.class)).syncProviderAvailability(providerId, LocalDate.now(), true);
			} else {
				assertThrows(AuthorizationException.class, () -> invoke(f, f.construct(SystemResource.class), sync));
				verifyNoInteractions(f.dependency(EpicSyncManager.class));
			}
		}
	}

	@Test
	public void testOperationsAreHiddenOutsideLocalEvenForAdministrators() throws Exception {
		Fixture f = new Fixture();
		f.account.setRoleId(RoleId.ADMINISTRATOR);
		when(f.dependency(Configuration.class).isLocal()).thenReturn(false);
		SystemResource resource = f.construct(SystemResource.class);
		assertThrows(NotFoundException.class, () -> resource.testException());
		assertThrows(NotFoundException.class, () -> resource.resetWay2HealthIncidents());
		verifyNoInteractions(f.dependency(Way2HealthService.class));
	}

	private Object invoke(Fixture f, SystemResource resource, Operation operation) throws Exception {
		return f.call(resource, SystemResource.class, operation.method, operation.verb, operation.path, operation.arguments);
	}
}
