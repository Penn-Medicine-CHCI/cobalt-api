package com.cobaltplatform.api.service;

import com.cobaltplatform.api.Configuration;
import com.cobaltplatform.api.DisposablePostgresTestExecutor;
import com.cobaltplatform.api.cache.CaffeineCache;
import com.cobaltplatform.api.error.ConsoleErrorReporter;
import com.cobaltplatform.api.model.db.Institution.InstitutionId;
import com.cobaltplatform.api.model.security.SamlIdentityProvider;
import com.cobaltplatform.api.model.security.SigningCredentials;
import com.cobaltplatform.api.util.Authenticator;
import com.cobaltplatform.api.util.Formatter;
import com.cobaltplatform.api.util.JsonMapper;
import com.cobaltplatform.api.util.LinkGenerator;
import com.cobaltplatform.api.util.Normalizer;
import com.cobaltplatform.api.util.SensitiveDataStorageLocation;
import com.cobaltplatform.api.util.db.DatabaseProvider;
import com.google.inject.Guice;
import com.lokalized.Strings;
import com.pyranid.Database;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.junit.Test;
import org.postgresql.ds.PGSimpleDataSource;

import java.io.StringReader;
import java.io.StringWriter;
import java.io.Writer;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.junit.Assert.*;

public class AccountTypeReportTests {
	private static final InstitutionId BB = InstitutionId.COBALT_COURSES;
	private static final String MHP = "MENTAL_HEALTH_PROFESSIONAL";

	@Test
	public void typedDownloadsIncludeAdministratorsAndTestsWithoutChangingOtherInstitutions() throws Exception {
		DisposablePostgresTestExecutor.run(connection -> {
			try (Statement statement = connection.createStatement()) {
				statement.execute(Files.readString(Path.of("src/test/resources/reports/account-type-reports.sql")));
				statement.execute(Files.readString(Path.of("sql/updates/248-ip-geolocation.sql")));
			}

			Database database = database(connection);
			ReportingService reports = reports(database);
			List<Export> allAccounts = List.of(reports::runMcbDownloadReportCsv, reports::runBuildingHealthySleepDownloadReportCsv,
					reports::runParentingTeensWrapUpReportCsv, reports::runUnderstandingTraumaWrapUpReportCsv,
					reports::runBuildingHealthySleepWrapUpReportCsv, reports::runCourseFeedbackReportCsv,
					reports::runAccountGeolocationReportCsv);
			for (Export export : allAccounts)
				assertTypes(export, "ADMINISTRATOR", MHP, "PARENT", "TEST_ONLY", "USER");
			assertTypes(reports::runAdminAnalyticsAccountSignupUnverifiedReportCsv, "", "ADMINISTRATOR", MHP, "PARENT", "TEST_ONLY", "USER");
			assertTypes(reports::runAdminAnalyticsSignInPageviewNoAccountReportCsv, "");
			assertTypes(reports::runAdminAnalyticsAccountOnboardingIncompleteReportCsv, "USER");
			assertTypes(reports::runAdminAnalyticsAccountOnboardingCompleteReportCsv, "ADMINISTRATOR", MHP, "PARENT", "TEST_ONLY");
			assertTypes(reports::runAccountOnboardingCompleteV2ReportCsv, "ADMINISTRATOR", MHP, "PARENT", "TEST_ONLY");

			UUID adminId = database.queryForObject("SELECT account_id FROM account WHERE institution_id=? AND role_id='ADMINISTRATOR'",
					UUID.class, BB).orElseThrow();
			try (CSVParser csv = run(BB, (id, start, end, zone, locale, writer) ->
					reports.runAccountTimelineReportCsv(id, adminId, start, end, zone, locale, writer))) {
				List<CSVRecord> rows = csv.getRecords();
				assertFalse(rows.isEmpty());
				for (CSVRecord row : rows)
					assertEquals("ADMINISTRATOR", row.get("account_type"));
			}

			try (CSVParser csv = run(InstitutionId.COBALT, reports::runMcbDownloadReportCsv)) {
				assertFalse(csv.getHeaderMap().containsKey("account_type"));
				List<CSVRecord> rows = csv.getRecords();
				assertEquals(3, rows.size());
				assertTrue(rows.stream().allMatch(CSVRecord::isConsistent));
			}

			database.execute("DELETE FROM institution_course WHERE institution_id=?", BB);
			assertTypes(reports::runBuildingHealthySleepDownloadReportCsv);
		});
	}

	private static void assertTypes(Export export, String... expected) throws Exception {
		try (CSVParser csv = run(BB, export)) {
			assertTrue(csv.getHeaderMap().containsKey("account_type"));
			List<CSVRecord> rows = csv.getRecords();
			assertTrue(rows.stream().allMatch(CSVRecord::isConsistent));
			assertEquals(List.of(expected), rows.stream().map(row -> row.get("account_type")).sorted().toList());
			for (CSVRecord row : rows) {
				if (row.isMapped("email"))
					assertEquals(row.get("account_type") + "@example.org", row.get("email"));
			}
		}
	}

	private interface Export {
		void write(InstitutionId id, LocalDateTime from, LocalDateTime to, ZoneId zone, Locale locale, Writer writer);
	}

	private static CSVParser run(InstitutionId institutionId, Export export) throws Exception {
		StringWriter writer = new StringWriter();
		export.write(institutionId, LocalDateTime.parse("2025-12-01T00:00"), LocalDateTime.parse("2026-02-01T00:00"),
				ZoneOffset.UTC, Locale.US, writer);
		return CSVFormat.DEFAULT.withFirstRecordAsHeader().parse(new StringReader(writer.toString()));
	}

	private static Database database(Connection connection) throws Exception {
		PGSimpleDataSource source = new PGSimpleDataSource();
		source.setUrl(connection.getMetaData().getURL());
		source.setUser(connection.getMetaData().getUserName());
		source.setPassword(System.getProperty("cobalt.test.postgres.adminPassword", "password"));
		source.setCurrentSchema("cobalt,public");
		return Database.forDataSource(source).instanceProvider(Guice.createInjector()::getInstance).timeZone(ZoneOffset.UTC).build();
	}

	private static ReportingService reports(Database database) {
		// These reports only need the disposable database. Avoid LocalStack and signing credentials.
		Configuration configuration = new Configuration("local") {
			@Override protected <T> T valueFor(String key, Class<T> type, Boolean required) {
				if (type == SensitiveDataStorageLocation.class) return type.cast(SensitiveDataStorageLocation.FILESYSTEM);
				if (type == String.class) return type.cast("test");
				if (type == Boolean.class) return type.cast(false);
				return super.valueFor(key, type, required);
			}
			@Override protected SigningCredentials loadSigningCredentials(String namePrefix) { return null; }
			@Override protected Map<String, Object> determineSamlSettings(SamlIdentityProvider provider, SigningCredentials credentials) {
				return Map.of();
			}
		};
		Strings strings = (Strings) Proxy.newProxyInstance(Strings.class.getClassLoader(), new Class[]{Strings.class},
				(proxy, method, args) -> args[0]);
		DatabaseProvider databases = new DatabaseProvider(database, database);
		JsonMapper mapper = new JsonMapper();
		InstitutionService institutions = new InstitutionService(databases, mapper, configuration, strings, () -> null, () -> null);
		CaffeineCache cache = new CaffeineCache(10);
		Formatter formatter = new Formatter(cache, () -> null, () -> cache, strings);
		AccountService accounts = new AccountService(() -> null, () -> null, () -> null, () -> null, () -> null,
				databases, cache, new Authenticator(configuration, () -> null), new Normalizer(), formatter, mapper,
				configuration, () -> null, () -> institutions, new LinkGenerator(configuration, () -> institutions, () -> null),
				new ConsoleErrorReporter(), strings);
		return new ReportingService(() -> institutions, () -> accounts, () -> null, () -> null, databases, strings, formatter, configuration);
	}
}
