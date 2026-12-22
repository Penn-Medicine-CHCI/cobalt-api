package com.cobaltplatform.api.web.resource;

import com.cobaltplatform.api.Configuration;
import com.cobaltplatform.api.model.db.Account;
import com.cobaltplatform.api.model.db.AccountSource.AccountSourceId;
import com.cobaltplatform.api.model.db.Institution.InstitutionId;
import com.cobaltplatform.api.model.db.Role.RoleId;
import com.cobaltplatform.api.service.AccountService;
import com.cobaltplatform.api.service.InstitutionService;
import com.cobaltplatform.api.util.Authenticator;
import com.cobaltplatform.api.util.LinkGenerator;
import com.soklet.web.HttpMethod;
import com.soklet.web.exception.AuthorizationException;
import com.soklet.web.exception.NotFoundException;
import com.soklet.web.response.RedirectResponse;
import org.junit.Test;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.Optional;

import static com.cobaltplatform.api.web.resource.AuthorizationTestSupport.*;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class SamlResourceAuthorizationTests {
	@Test
	public void simulatorIsHiddenOutsideLocalAndWhenRealAuthenticationIsEnabled() throws Exception {
		for (boolean local : new boolean[]{false, true}) {
			for (boolean real : new boolean[]{false, true}) {
				if (local && !real) continue;
				Fixture f = new Fixture();
				when(f.dependency(Configuration.class).isLocal()).thenReturn(local);
				when(f.dependency(Configuration.class).getShouldUseRealAuthentication()).thenReturn(real);
				SamlResource resource = f.construct(SamlResource.class);
				assertThrows(NotFoundException.class, () -> login(f, resource));
				assertThrows(NotFoundException.class, () -> assertion(f, resource, account(RoleId.ADMINISTRATOR)));
				verifyNoInteractions(f.dependency(AccountService.class), f.dependency(Authenticator.class), f.dependency(InstitutionService.class));
			}
		}
	}

	@Test
	public void localSimulatorRejectsRealForeignAndNonSsoAccountsBeforeIssuingTokens() throws Exception {
		for (int variation = 0; variation < 4; variation++) {
			Fixture f = localFixture();
			Account target = testAccount();
			if (variation == 0) target.setTestAccount(false);
			if (variation == 1) target.setTestAccount(null);
			if (variation == 2) target.setInstitutionId(InstitutionId.COBALT_IC);
			if (variation == 3) target.setAccountSourceId(AccountSourceId.EMAIL_PASSWORD);
			when(f.dependency(AccountService.class).findAccountById(target.getAccountId())).thenReturn(Optional.of(target));
			assertThrows(AuthorizationException.class, () -> assertion(f, f.construct(SamlResource.class), target));
			verifyNoInteractions(f.dependency(Authenticator.class));
		}
	}

	@Test
	public void localSimulatorStillSignsInEligibleSyntheticAccounts() throws Exception {
		Fixture f = localFixture();
		Account target = testAccount();
		when(f.dependency(AccountService.class).findAccountById(target.getAccountId())).thenReturn(Optional.of(target));
		when(f.dependency(Authenticator.class).generateAccessToken(target.getAccountId(), target.getRoleId())).thenReturn("synthetic-token");
		when(f.dependency(LinkGenerator.class).generateAuthenticationLink("https://example.invalid", "synthetic-token"))
				.thenReturn("https://example.invalid/authenticate");
		RedirectResponse response = (RedirectResponse) assertion(f, f.construct(SamlResource.class), target);
		assertEquals("https://example.invalid/authenticate", response.url());
		verify(f.dependency(Authenticator.class)).generateAccessToken(target.getAccountId(), target.getRoleId());
	}

	private Fixture localFixture() {
		Fixture f = new Fixture();
		when(f.dependency(Configuration.class).isLocal()).thenReturn(true);
		when(f.dependency(Configuration.class).getShouldUseRealAuthentication()).thenReturn(false);
		return f;
	}

	private Account testAccount() {
		Account account = account(RoleId.ADMINISTRATOR);
		account.setTestAccount(true);
		account.setAccountSourceId(AccountSourceId.COBALT_SSO);
		return account;
	}

	private Object login(Fixture f, SamlResource resource) throws Exception {
		return f.call(resource, SamlResource.class, "samlLogin", HttpMethod.GET, "/saml/login",
				Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(),
				mock(HttpServletRequest.class), mock(HttpServletResponse.class));
	}

	private Object assertion(Fixture f, SamlResource resource, Account target) throws Exception {
		HttpServletRequest request = mock(HttpServletRequest.class);
		when(request.getParameter("accountId")).thenReturn(target.getAccountId().toString());
		return f.call(resource, SamlResource.class, "samlAssertion", HttpMethod.POST, "/saml/assertion",
				Optional.of("https://example.invalid"), Optional.empty(), Optional.empty(), "form", request, mock(HttpServletResponse.class));
	}
}
