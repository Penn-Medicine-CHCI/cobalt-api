/*
 * Copyright 2021 The University of Pennsylvania and Penn Medicine
 *
 * Originally created at the University of Pennsylvania and Penn Medicine by:
 * Dr. David Asch; Dr. Lisa Bellini; Dr. Cecilia Livesey; Kelley Kugler; and Dr. Matthew Press.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.cobaltplatform.api.web.resource;

import com.cobaltplatform.api.Configuration;
import com.cobaltplatform.api.cache.Cache;
import com.cobaltplatform.api.cache.DistributedCache;
import com.cobaltplatform.api.cache.LocalCache;
import com.cobaltplatform.api.context.CurrentContext;
import com.cobaltplatform.api.integration.acuity.AcuitySchedulingCache;
import com.cobaltplatform.api.integration.acuity.AcuitySchedulingClient;
import com.cobaltplatform.api.integration.enterprise.EnterprisePluginProvider;
import com.cobaltplatform.api.integration.epic.EpicSyncManager;
import com.cobaltplatform.api.integration.tableau.TableauClient;
import com.cobaltplatform.api.integration.tableau.request.AccessTokenRequest;
import com.cobaltplatform.api.model.api.request.CreateCommunitySubscriberNotificationRequest;
import com.cobaltplatform.api.model.api.request.CreateMarketingSiteOutreachRequest;
import com.cobaltplatform.api.model.db.Account;
import com.cobaltplatform.api.model.db.Institution;
import com.cobaltplatform.api.model.db.Institution.InstitutionId;
import com.cobaltplatform.api.model.db.Role.RoleId;
import com.cobaltplatform.api.model.security.AuthenticationRequired;
import com.cobaltplatform.api.service.AuthorizationService;
import com.cobaltplatform.api.service.CommunityService;
import com.cobaltplatform.api.service.IpGeolocationService;
import com.cobaltplatform.api.service.InstitutionService;
import com.cobaltplatform.api.service.ProviderService;
import com.cobaltplatform.api.service.SystemService;
import com.cobaltplatform.api.service.Way2HealthService;
import com.cobaltplatform.api.util.Authenticator;
import com.cobaltplatform.api.util.CryptoUtility;
import com.cobaltplatform.api.util.Formatter;
import com.cobaltplatform.api.web.request.RequestBodyParser;
import com.cobaltplatform.api.web.response.ResponseGenerator;
import com.lokalized.Strings;
import com.soklet.web.annotation.GET;
import com.soklet.web.annotation.POST;
import com.soklet.web.annotation.PUT;
import com.soklet.web.annotation.QueryParameter;
import com.soklet.web.annotation.RequestBody;
import com.soklet.web.annotation.Resource;
import com.soklet.web.exception.AuthorizationException;
import com.soklet.web.exception.AuthenticationException;
import com.soklet.web.exception.NotFoundException;
import com.soklet.web.response.ApiResponse;
import com.soklet.web.response.BinaryResponse;

import javax.annotation.Nonnull;
import javax.annotation.concurrent.ThreadSafe;
import javax.inject.Inject;
import javax.inject.Provider;
import javax.inject.Singleton;
import java.security.PublicKey;
import java.security.Security;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.UUID;

import static java.util.Objects.requireNonNull;

/**
 * @author Transmogrify, LLC.
 */
@Resource
@Singleton
@ThreadSafe
public class SystemResource {
	@Nonnull
	private final Provider<ProviderService> providerServiceProvider;
	@Nonnull
	private final SystemService systemService;
	@Nonnull
	private final CommunityService communityService;
	@Nonnull
	private final IpGeolocationService ipGeolocationService;
	@Nonnull
	private final Configuration configuration;
	@Nonnull
	private final Cache localCache;
	@Nonnull
	private final Cache distributedCache;
	@Nonnull
	private final Authenticator authenticator;
	@Nonnull
	private final AcuitySchedulingCache acuitySchedulingCache;
	@Nonnull
	private final AcuitySchedulingClient acuitySchedulingClient;
	@Nonnull
	private final EpicSyncManager epicSyncManager;
	@Nonnull
	private final Way2HealthService way2HealthService;
	@Nonnull
	private final RequestBodyParser requestBodyParser;
	@Nonnull
	private final EnterprisePluginProvider enterprisePluginProvider;
	@Nonnull
	private final AuthorizationService authorizationService;
	@Nonnull
	private final InstitutionService institutionService;
	@Nonnull
	private final Provider<CurrentContext> currentContextProvider;
	@Nonnull
	private final Formatter formatter;
	@Nonnull
	private final Strings strings;

	@Inject
	public SystemResource(@Nonnull SystemService systemService,
												@Nonnull CommunityService communityService,
												@Nonnull IpGeolocationService ipGeolocationService,
												@Nonnull Configuration configuration,
												@Nonnull @LocalCache Cache localCache,
												@Nonnull @DistributedCache Cache distributedCache,
												@Nonnull Authenticator authenticator,
												@Nonnull AcuitySchedulingCache acuitySchedulingCache,
												@Nonnull AcuitySchedulingClient acuitySchedulingClient,
												@Nonnull EpicSyncManager epicSyncManager,
												@Nonnull Way2HealthService way2HealthService,
												@Nonnull RequestBodyParser requestBodyParser,
												@Nonnull EnterprisePluginProvider enterprisePluginProvider,
												@Nonnull AuthorizationService authorizationService,
												@Nonnull InstitutionService institutionService,
												@Nonnull Provider<CurrentContext> currentContextProvider,
												@Nonnull Formatter formatter,
												@Nonnull Strings strings,
												@Nonnull Provider<ProviderService> providerServiceProvider) {
		requireNonNull(providerServiceProvider);
		this.providerServiceProvider = providerServiceProvider;
		requireNonNull(systemService);
		requireNonNull(communityService);
		requireNonNull(ipGeolocationService);
		requireNonNull(configuration);
		requireNonNull(localCache);
		requireNonNull(distributedCache);
		requireNonNull(authenticator);
		requireNonNull(acuitySchedulingCache);
		requireNonNull(acuitySchedulingClient);
		requireNonNull(epicSyncManager);
		requireNonNull(way2HealthService);
		requireNonNull(requestBodyParser);
		requireNonNull(enterprisePluginProvider);
		requireNonNull(authorizationService);
		requireNonNull(institutionService);
		requireNonNull(requestBodyParser);
		requireNonNull(currentContextProvider);
		requireNonNull(formatter);
		requireNonNull(strings);

		this.systemService = systemService;
		this.communityService = communityService;
		this.ipGeolocationService = ipGeolocationService;
		this.configuration = configuration;
		this.localCache = localCache;
		this.distributedCache = distributedCache;
		this.authenticator = authenticator;
		this.acuitySchedulingCache = acuitySchedulingCache;
		this.acuitySchedulingClient = acuitySchedulingClient;
		this.epicSyncManager = epicSyncManager;
		this.way2HealthService = way2HealthService;
		this.requestBodyParser = requestBodyParser;
		this.enterprisePluginProvider = enterprisePluginProvider;
		this.authorizationService = authorizationService;
		this.institutionService = institutionService;
		this.currentContextProvider = currentContextProvider;
		this.formatter = formatter;
		this.strings = strings;
	}

	@Nonnull
	@GET("/")
	public BinaryResponse index() {
		return ResponseGenerator.utf8Response(getStrings().get("Cobalt Backend"), "text/plain");
	}

	@GET("/favicon.ico")
	public void favicon() {
		throw new NotFoundException();
	}

	@Nonnull
	@GET("/system/configuration")
	public ApiResponse systemConfiguration() {
		ZoneId displayTimezone = ZoneId.of("America/New_York");
		String ttlCache = Security.getProperty("networkaddress.cache.ttl");

		if (ttlCache == null)
			ttlCache = "[unspecified]";

		String pinnedTtlCache = ttlCache;

		return new ApiResponse(new HashMap<String, Object>() {{
			put("environment", getConfiguration().getEnvironment());
			put("buildTimestamp", getConfiguration().getBuildTimestamp());
			put("buildTimestampDescription", getFormatter().formatTimestampDescription(getConfiguration().getBuildTimestamp(), displayTimezone));
			put("deploymentTimestamp", getConfiguration().getDeploymentTimestamp());
			put("deploymentTimestampDescription", getFormatter().formatTimestampDescription(getConfiguration().getDeploymentTimestamp(), displayTimezone));
			put("uptime", getFormatter().formatDuration(Duration.between(getConfiguration().getDeploymentTimestamp(), Instant.now())));
			put("nodeIdentifier", getConfiguration().getNodeIdentifier());
			put("security", Map.of(
					"networkaddress.cache.ttl", pinnedTtlCache
			));
			// put("gitBranch", getConfiguration().getGitBranch());
			// put("gitCommitHash", getConfiguration().getGitCommitHash());
		}});
	}

	@Nonnull
	@GET("/system/health-check")
	public BinaryResponse healthCheck() {
		return ResponseGenerator.utf8Response("OK", "text/plain");
	}

	@Nonnull
	@GET("/system/local-cache")
	@AuthenticationRequired(RoleId.ADMINISTRATOR)
	public ApiResponse localCache() {
		requireAdministrator();
		List<String> cacheKeys = new ArrayList<>(getLocalCache().getKeys());
		Collections.sort(cacheKeys);

		return new ApiResponse(new HashMap<String, Object>() {{
			put("cacheKeys", cacheKeys);
		}});
	}

	@Nonnull
	@GET("/system/distributed-cache")
	@AuthenticationRequired(RoleId.ADMINISTRATOR)
	public ApiResponse distributedCache() {
		requireAdministrator();
		if (!getConfiguration().getShouldEnableCacheDebugging())
			throw new UnsupportedOperationException("Cache debugging is disabled in this environment");

		List<String> cacheKeys = new ArrayList<>(getDistributedCache().getKeys());
		Collections.sort(cacheKeys);

		return new ApiResponse(new HashMap<String, Object>() {{
			put("cacheKeys", cacheKeys);
		}});
	}

	@Nonnull
	@PUT("/system/local-cache/invalidate")
	@AuthenticationRequired(RoleId.ADMINISTRATOR)
	public ApiResponse invalidateLocalCache() {
		requireAdministrator();
		getLocalCache().invalidateAll();
		return new ApiResponse(204);
	}

	@Nonnull
	@PUT("/system/distributed-cache/invalidate")
	@AuthenticationRequired(RoleId.ADMINISTRATOR)
	public ApiResponse invalidateDistributedCache() {
		requireAdministrator();
		getDistributedCache().invalidateAll();
		return new ApiResponse(204);
	}

	@Nonnull
	@GET("/system/acuity-scheduling-cache/availability-classes")
	@AuthenticationRequired(RoleId.ADMINISTRATOR)
	public ApiResponse acuitySchedulingCacheAvailabilityClasses() {
		requireAdministrator();
		SortedSet<String> cacheKeys = new TreeSet<>(getAcuitySchedulingCache().getAvailabilityClassesCacheKeys());

		return new ApiResponse(new HashMap<String, Object>() {{
			put("cacheKeys", cacheKeys);
		}});
	}

	@Nonnull
	@PUT("/system/acuity-scheduling-cache/availability-classes/invalidate")
	@AuthenticationRequired(RoleId.ADMINISTRATOR)
	public ApiResponse invalidateAcuitySchedulingCacheAvailabilityClasses() {
		requireAdministrator();
		getAcuitySchedulingCache().invalidateAvailabilityClassesCache();
		return new ApiResponse(204);
	}

	@Nonnull
	@GET("/system/acuity-scheduling-cache/availability-times")
	@AuthenticationRequired(RoleId.ADMINISTRATOR)
	public ApiResponse acuitySchedulingCacheAvailabilityTimes() {
		requireAdministrator();
		SortedSet<String> cacheKeys = new TreeSet<>(getAcuitySchedulingCache().getAvailabilityTimesCacheKeys());

		return new ApiResponse(new HashMap<String, Object>() {{
			put("cacheKeys", cacheKeys);
		}});
	}

	@Nonnull
	@PUT("/system/acuity-scheduling-cache/availability-times/invalidate")
	@AuthenticationRequired(RoleId.ADMINISTRATOR)
	public ApiResponse invalidateAcuitySchedulingCacheAvailabilityTimes() {
		requireAdministrator();
		getAcuitySchedulingCache().invalidateAvailabilityTimesCache();
		return new ApiResponse(204);
	}

	@Nonnull
	@GET("/system/acuity-scheduling/call-frequency-histogram")
	@AuthenticationRequired(RoleId.ADMINISTRATOR)
	public ApiResponse acuityCallFrequencyHistogram() {
		requireAdministrator();
		SortedMap<String, Long> callFrequencyHistogram = getAcuitySchedulingClient().getCallFrequencyHistogram();

		return new ApiResponse(new HashMap<String, Object>() {{
			put("callFrequencyHistogram", callFrequencyHistogram);
		}});
	}

	@Nonnull
	@POST("/system/epic/sync-provider")
	@AuthenticationRequired(RoleId.ADMINISTRATOR)
	public ApiResponse epicSyncProvider(@Nonnull @QueryParameter UUID providerId,
																			@Nonnull @QueryParameter LocalDate date) {
		requireProviderAdministration(providerId);
		getEpicSyncManager().syncProviderAvailability(providerId, date, true);
		return new ApiResponse();
	}

	@Nonnull
	@POST("/system/test-exception")
	@AuthenticationRequired(RoleId.ADMINISTRATOR)
	public ApiResponse testException() {
		requireLocalMaintenance();
		throw new RuntimeException("This is a manually-triggered exception");
	}

	@Nonnull
	@GET("/system/public-key")
	public ApiResponse publicKey() {
		PublicKey publicKey = getConfiguration().getSigningCredentials().getX509Certificate().getPublicKey();

		return new ApiResponse(new HashMap<String, Object>() {{
			put("algorithm", publicKey.getAlgorithm());
			put("jcaAlgorithm", getAuthenticator().getJcaSignatureAlgorithm());
			put("format", publicKey.getFormat());
			put("publicKey", CryptoUtility.base64Representation(publicKey));
		}});
	}

	/**
	 * Special endpoint to force re-sync of old availability.  A one-time thing in production to backfill for analytics.
	 */
	@Nonnull
	@POST("/system/sync-past-provider-availability")
	@AuthenticationRequired
	public ApiResponse syncPastProviderAvailability(@Nonnull @QueryParameter Optional<LocalDate> startingAtDate,
																									@Nonnull @QueryParameter Optional<UUID> providerId) {
		requireNonNull(startingAtDate);
		requireNonNull(providerId);

		Account account = requireAdministrator();

		// This is slow, do it on a background thread
		new Thread() {
			@Override
			public void run() {
				getSystemService().syncPastProviderAvailability(account.getInstitutionId(), startingAtDate.orElse(null));
			}
		}.start();

		return new ApiResponse();
	}

	/**
	 * Special endpoint to force re-sync of availability.
	 */
	@Nonnull
	@POST("/system/sync-provider-availability")
	@AuthenticationRequired
	public ApiResponse syncProviderAvailability(@Nonnull @QueryParameter UUID providerId,
																							@Nonnull @QueryParameter Optional<LocalDate> startingAtDate,
																							@Nonnull @QueryParameter Optional<LocalDate> endingAtDate) {
		requireNonNull(providerId);
		requireNonNull(startingAtDate);
		requireNonNull(endingAtDate);

		requireProviderAdministration(providerId);

		// This is slow, do it on a background thread
		new Thread() {
			@Override
			public void run() {
				getSystemService().syncProviderAvailability(providerId, startingAtDate.orElse(null), endingAtDate.orElse(null));
			}
		}.start();

		return new ApiResponse();
	}

	/**
	 * Simplify Way2Health testing by permitting the mock client to be "reset" so incidents can be re-fetched.
	 *
	 * @return API response (nonnull)
	 */
	@Nonnull
	@POST("/system/reset-way2health-incidents")
	@AuthenticationRequired(RoleId.ADMINISTRATOR)
	public ApiResponse resetWay2HealthIncidents() {
		requireLocalMaintenance();
		getWay2HealthService().resetIncidents();
		return new ApiResponse();
	}

	@Nonnull
	@POST("/system/marketing-site-outreach")
	public ApiResponse createMarketingSiteOutreach(@Nonnull @RequestBody String requestBody) {
		CreateMarketingSiteOutreachRequest request = getRequestBodyParser().parse(requestBody, CreateMarketingSiteOutreachRequest.class);
		getSystemService().createMarketingSiteOutreach(request);
		return new ApiResponse();
	}

	@Nonnull
	@POST("/system/community/notify-subscribers")
	@AuthenticationRequired
	public ApiResponse notifyCommunitySubscribers(@Nonnull @RequestBody String requestBody) {
		requireNonNull(requestBody);

		if (getCurrentContext().getAccount().get().getRoleId() != RoleId.ADMINISTRATOR)
			throw new AuthorizationException();

		CreateCommunitySubscriberNotificationRequest request = getRequestBodyParser().parse(requestBody, CreateCommunitySubscriberNotificationRequest.class);
		getCommunityService().notifySubscribers(request);

		return new ApiResponse();
	}

	@Nonnull
	@POST("/system/ip-geolocations/process")
	@AuthenticationRequired
	public ApiResponse processIpGeolocations(@Nonnull @QueryParameter Optional<Integer> limit,
																					 @Nonnull @QueryParameter Optional<Boolean> includeFailed) {
		requireNonNull(limit);
		requireNonNull(includeFailed);

		if (getCurrentContext().getAccount().get().getRoleId() != RoleId.ADMINISTRATOR)
			throw new AuthorizationException();

		IpGeolocationService.ProcessingResult processingResult = getIpGeolocationService()
				.processPendingIpGeolocations(limit.orElse(null), includeFailed.orElse(false));

		return new ApiResponse(new HashMap<String, Object>() {{
			put("claimedCount", processingResult.getClaimedCount());
			put("succeededCount", processingResult.getSucceededCount());
			put("failedCount", processingResult.getFailedCount());
			put("skippedInvalidCount", processingResult.getSkippedInvalidCount());
			put("skippedPrivateCount", processingResult.getSkippedPrivateCount());
		}});
	}

	@Nonnull
	@GET("/system/tableau-test")
	@AuthenticationRequired
	public BinaryResponse tableauTest() throws Exception {
		CurrentContext currentContext = getCurrentContext();
		Account account = currentContext.getAccount().get();
		Institution institution = getInstitutionService().findInstitutionById(currentContext.getInstitutionId()).get();

		if (!getAuthorizationService().canViewAnalytics(institution.getInstitutionId(), account))
			throw new AuthorizationException();

		TableauClient tableauClient = getEnterprisePluginProvider().enterprisePluginForInstitutionId(institution.getInstitutionId()).tableauClient().orElse(null);

		if (tableauClient == null)
			throw new NotFoundException();

		String jwt = tableauClient.generateDirectTrustJwt(new AccessTokenRequest.Builder(institution.getTableauEmailAddress())
				.scopes(List.of("tableau:views:embed"))
				.claims(Map.of("https://tableau.com/oda", "true"))
				.build());

		// Verify that this JWT is legal
		tableauClient.authenticateUsingDirectTrustJwt(jwt, institution.getTableauContentUrl());

		String html = """
				<html>
				<head></head>
					<script type='module' src='$TABLEAU_API_BASE_URL/javascripts/api/tableau.embedding.3.latest.min.js'></script>
					<tableau-viz id='tableau-viz' token='$TABLEAU_JWT' src='$TABLEAU_API_BASE_URL/t/$TABLEAU_CONTENT_URL/views/$TABLEAU_VIEW_NAME/$TABLEAU_REPORT_NAME' hide-tabs toolbar='hidden'></tableau-viz>
				<body></body>
				</html>
				"""
				.replace("$TABLEAU_JWT", jwt)
				.replace("$TABLEAU_API_BASE_URL", institution.getTableauApiBaseUrl())
				.replace("$TABLEAU_CONTENT_URL", institution.getTableauContentUrl())
				.replace("$TABLEAU_VIEW_NAME", institution.getTableauViewName())
				.replace("$TABLEAU_REPORT_NAME", institution.getTableauReportName());

		return ResponseGenerator.utf8Response(html, "text/html");
	}

	@Nonnull
	@POST("/system/beiwe-heartbeat")
	public BinaryResponse beiweHeartbeat() {
		return ResponseGenerator.utf8Response("OK", "text/plain");
	}

	@Nonnull
	protected SystemService getSystemService() {
		return this.systemService;
	}

	@Nonnull
	protected CommunityService getCommunityService() {
		return this.communityService;
	}

	@Nonnull
	protected Configuration getConfiguration() {
		return this.configuration;
	}

	@Nonnull
	protected Cache getLocalCache() {
		return this.localCache;
	}

	@Nonnull
	protected Cache getDistributedCache() {
		return this.distributedCache;
	}

	@Nonnull
	protected Authenticator getAuthenticator() {
		return this.authenticator;
	}

	@Nonnull
	protected AcuitySchedulingCache getAcuitySchedulingCache() {
		return this.acuitySchedulingCache;
	}

	@Nonnull
	protected AcuitySchedulingClient getAcuitySchedulingClient() {
		return this.acuitySchedulingClient;
	}

	@Nonnull
	protected Formatter getFormatter() {
		return this.formatter;
	}

	@Nonnull
	protected Strings getStrings() {
		return this.strings;
	}

	@Nonnull
	protected EpicSyncManager getEpicSyncManager() {
		return this.epicSyncManager;
	}

	@Nonnull
	protected Way2HealthService getWay2HealthService() {
		return this.way2HealthService;
	}

	@Nonnull
	protected RequestBodyParser getRequestBodyParser() {
		return this.requestBodyParser;
	}

	@Nonnull
	protected Account requireAdministrator() {
		Account account = getCurrentContext().getAccount().orElseThrow(AuthenticationException::new);

		if (account.getRoleId() != RoleId.ADMINISTRATOR
				|| account.getInstitutionId() != getCurrentContext().getInstitutionId())
			throw new AuthorizationException();

		return account;
	}

	protected void requireProviderAdministration(@Nonnull UUID providerId) {
		Account account = requireAdministrator();
		com.cobaltplatform.api.model.db.Provider provider = providerServiceProvider.get().findProviderById(providerId)
				.orElseThrow(NotFoundException::new);

		if (provider.getInstitutionId() != account.getInstitutionId())
			throw new AuthorizationException();
	}

	protected void requireLocalMaintenance() {
		requireAdministrator();

		if (!Boolean.TRUE.equals(getConfiguration().isLocal()))
			throw new NotFoundException();
	}

	@Nonnull
	protected CurrentContext getCurrentContext() {
		return this.currentContextProvider.get();
	}

	@Nonnull
	protected EnterprisePluginProvider getEnterprisePluginProvider() {
		return this.enterprisePluginProvider;
	}

	@Nonnull
	protected AuthorizationService getAuthorizationService() {
		return this.authorizationService;
	}

	@Nonnull
	protected InstitutionService getInstitutionService() {
		return this.institutionService;
	}

	@Nonnull
	protected IpGeolocationService getIpGeolocationService() {
		return this.ipGeolocationService;
	}
}
