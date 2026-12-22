package com.cobaltplatform.api.service;

import com.cobaltplatform.api.DisposablePostgresTestExecutor;
import com.cobaltplatform.api.model.api.request.*;
import com.cobaltplatform.api.model.db.*;
import com.cobaltplatform.api.model.db.Institution.InstitutionId;
import com.cobaltplatform.api.model.db.Role.RoleId;
import com.cobaltplatform.api.model.service.FileUploadResult;
import com.cobaltplatform.api.util.ValidationException;
import com.cobaltplatform.api.web.resource.*;
import com.cobaltplatform.api.web.resource.AuthorizationTestSupport.Fixture;
import com.pyranid.Database;
import com.soklet.web.HttpMethod;
import com.soklet.web.exception.AuthorizationException;
import com.soklet.web.exception.NotFoundException;
import org.junit.Test;
import org.postgresql.ds.PGSimpleDataSource;

import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static com.cobaltplatform.api.web.resource.AuthorizationTestSupport.account;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

/** Real service mutations and persisted-state assertions in isolated PostgreSQL databases. */
public class AuthorizationMutationTests {
	@FunctionalInterface
	private interface Scenario { void run(Fixture f, Database db) throws Exception; }

	private void run(Scenario scenario) throws Exception {
		DisposablePostgresTestExecutor.run(connection -> {
			installFixture(connection);
			PGSimpleDataSource dataSource = new PGSimpleDataSource();
			dataSource.setURL(connection.getMetaData().getURL());
			dataSource.setUser(connection.getMetaData().getUserName());
			dataSource.setPassword(System.getProperty("cobalt.test.postgres.adminPassword", "password"));
			dataSource.setCurrentSchema("cobalt");
			Database database = Database.forDataSource(dataSource).build();
			Fixture f = new Fixture();
			f.useDatabase(database);
			scenario.run(f, database);
		});
	}

	@Test
	public void contentAdministrationRequiresBothRoleAndCapabilityBeforeEveryMutation() throws Exception {
		run((f, db) -> {
			f.real(AdminContentService.class);
			AdminResource resource = f.construct(AdminResource.class);
			UUID id = content(db, InstitutionId.COBALT, false);
			db.execute("INSERT INTO institution_content VALUES (?, 'COBALT', ?)", UUID.randomUUID(), id);
			for (RoleId role : new RoleId[]{RoleId.PATIENT, RoleId.ADMINISTRATOR}) {
				for (String capabilities : List.of("[]", "[\"CONTENT_ADMIN\"]")) {
					if (role == RoleId.ADMINISTRATOR && !capabilities.equals("[]")) continue;
					f.account.setRoleId(role);
					f.account.setAccountCapabilityTypeIdsAsString(capabilities);
					assertThrows(AuthorizationException.class, () -> resource.createContent("{}"));
					assertThrows(AuthorizationException.class, () -> resource.updateContent(id, "{}"));
					assertThrows(AuthorizationException.class, () -> resource.addContent(id));
					assertThrows(AuthorizationException.class, () -> resource.removeContent(id));
					assertThrows(AuthorizationException.class, () -> resource.publishContent(id));
					assertThrows(AuthorizationException.class, () -> resource.forceExpireContent(id));
					assertThrows(AuthorizationException.class, () -> resource.deleteContent(id));
					assertThrows(AuthorizationException.class, () -> resource.createContentImagePresignedUpload("{}"));
					assertThrows(AuthorizationException.class, () -> resource.createFileImagePresignedUpload("{}"));
					assertThrows(AuthorizationException.class, () -> resource.getContentById(id));
				}
			}
			assertFalse(db.queryForObject("SELECT published OR deleted_flag OR publish_end_date IS NOT NULL FROM content WHERE content_id=?", Boolean.class, id).orElseThrow());
			assertEquals(Integer.valueOf(1), db.queryForObject("SELECT COUNT(*) FROM institution_content", Integer.class).orElseThrow());
			assertEquals(Integer.valueOf(1), db.queryForObject("SELECT COUNT(*) FROM content", Integer.class).orElseThrow());
			verifyNoInteractions(f.dependency(SystemService.class));
		});
	}

	@Test
	public void authorizedContentAdminsCanCreateUpdatePublishExpireAndDeleteOwnedContent() throws Exception {
		run((f, db) -> {
			f.account.setRoleId(RoleId.ADMINISTRATOR);
			f.account.setAccountCapabilityTypeIdsAsString("[\"CONTENT_ADMIN\"]");
			AdminContentService service = f.real(AdminContentService.class);
			contentLookup(f, db);
			AdminResource resource = f.construct(AdminResource.class);
			CreateContentRequest request = contentRequest();
			resource.createContent(f.mapper.toJson(request));
			UUID id = db.queryForObject("SELECT content_id FROM content", UUID.class).orElseThrow();
			request.setTitle("Updated content");
			resource.updateContent(id, f.mapper.toJson(request));
			assertEquals("Updated content", db.queryForObject("SELECT title FROM content WHERE content_id=?", String.class, id).orElseThrow());
			resource.publishContent(id);
			resource.forceExpireContent(id);
			assertTrue(db.queryForObject("SELECT published AND publish_end_date < CURRENT_DATE FROM content WHERE content_id=?", Boolean.class, id).orElseThrow());
			resource.deleteContent(id);
			assertTrue(db.queryForObject("SELECT deleted_flag FROM content WHERE content_id=?", Boolean.class, id).orElseThrow());
			assertTrue(service.canAdministerContent(f.account));
		});
	}

	@Test
	public void sharedContentCanBeCuratedButForeignContentCannotBeModifiedOrReadWhenPrivate() throws Exception {
		run((f, db) -> {
			f.account.setRoleId(RoleId.ADMINISTRATOR);
			f.account.setAccountCapabilityTypeIdsAsString("[\"CONTENT_ADMIN\"]");
			f.real(AdminContentService.class);
			contentLookup(f, db);
			AdminResource resource = f.construct(AdminResource.class);
			UUID shared = content(db, InstitutionId.COBALT_IC, true);
			UUID hidden = content(db, InstitutionId.COBALT_IC, false);
			resource.addContent(shared);
			assertEquals(Integer.valueOf(1), db.queryForObject("SELECT COUNT(*) FROM institution_content WHERE content_id=?", Integer.class, shared).orElseThrow());
			assertThrows(ValidationException.class, () -> resource.publishContent(shared));
			assertThrows(ValidationException.class, () -> resource.forceExpireContent(shared));
			assertThrows(AuthorizationException.class, () -> resource.deleteContent(shared));
			assertThrows(NotFoundException.class, () -> resource.getContentById(hidden));
			assertThrows(NotFoundException.class, () -> resource.updateContent(hidden, f.mapper.toJson(contentRequest())));
			assertFalse(db.queryForObject("SELECT published OR deleted_flag OR publish_end_date IS NOT NULL FROM content WHERE content_id=?", Boolean.class, shared).orElseThrow());
			resource.removeContent(shared);
			assertEquals(Integer.valueOf(0), db.queryForObject("SELECT COUNT(*) FROM institution_content", Integer.class).orElseThrow());
		});
	}

	@Test
	public void contentUploadServiceRejectsUnprivilegedAndSpoofedActorsButAllowsContentAdmins() throws Exception {
		Fixture f = new Fixture();
		AdminContentService service = f.real(AdminContentService.class);
		CreateFileUploadRequest request = new CreateFileUploadRequest();
		request.setAccountId(f.account.getAccountId());
		request.setFilename("synthetic.txt");
		request.setContentType("text/plain");
		assertThrows(AuthorizationException.class, () -> service.createContentFileUpload(f.account, request, "content/files"));
		verifyNoInteractions(f.dependency(SystemService.class));
		f.account.setRoleId(RoleId.ADMINISTRATOR);
		f.account.setAccountCapabilityTypeIdsAsString("[\"CONTENT_ADMIN\"]");
		request.setAccountId(UUID.randomUUID());
		assertThrows(AuthorizationException.class, () -> service.createContentFileUpload(f.account, request, "content/files"));
		request.setAccountId(f.account.getAccountId());
		when(f.dependency(SystemService.class).createFileUpload(any())).thenReturn(mock(FileUploadResult.class));
		assertNotNull(service.createContentFileUpload(f.account, request, "content/files"));
		verify(f.dependency(SystemService.class)).createFileUpload(argThat(it -> Boolean.TRUE.equals(it.getPublicRead()) && f.account.getAccountId().equals(it.getAccountId())));
	}

	@Test
	public void groupSubmittersCanEditDraftsButOnlyScopedGroupAdminsCanApproveThem() throws Exception {
		run((f, db) -> {
			UUID id = UUID.randomUUID();
			db.execute("INSERT INTO group_session VALUES (?, 'COBALT', ?, 'NEW')", id, f.account.getAccountId());
			GroupSessionService service = spy(f.construct(GroupSessionService.class));
			f.dependencies.put(GroupSessionService.class, service);
			doAnswer(call -> db.queryForObject("SELECT * FROM group_session WHERE group_session_id=?", GroupSession.class, id))
					.when(service).findGroupSessionById(eq(id), any(Account.class));
			GroupSessionResource resource = f.construct(GroupSessionResource.class);
			GroupSession group = db.queryForObject("SELECT * FROM group_session WHERE group_session_id=?", GroupSession.class, id).orElseThrow();
			assertTrue(f.dependency(AuthorizationService.class).canEditGroupSession(group, f.account));
			for (String capabilities : List.of("[]", "[\"GROUP_SESSION_ADMIN\"]")) {
				f.account.setAccountCapabilityTypeIdsAsString(capabilities);
				assertThrows(AuthorizationException.class, () -> resource.updateGroupSessionStatus(id, "{\"groupSessionStatusId\":\"ADDED\"}"));
			}
			f.account.setRoleId(RoleId.ADMINISTRATOR);
			f.account.setAccountCapabilityTypeIdsAsString("[]");
			assertThrows(AuthorizationException.class, () -> resource.updateGroupSessionStatus(id, "{\"groupSessionStatusId\":\"ADDED\"}"));
			assertEquals("NEW", db.queryForObject("SELECT group_session_status_id FROM group_session WHERE group_session_id=?", String.class, id).orElseThrow());
			f.account.setAccountCapabilityTypeIdsAsString("[\"GROUP_SESSION_ADMIN\"]");
			f.account.setInstitutionId(InstitutionId.COBALT_IC);
			assertThrows(AuthorizationException.class, () -> resource.updateGroupSessionStatus(id, "{\"groupSessionStatusId\":\"ADDED\"}"));
			f.account.setInstitutionId(InstitutionId.COBALT);
			resource.updateGroupSessionStatus(id, "{\"groupSessionStatusId\":\"ADDED\"}");
			assertEquals("ADDED", db.queryForObject("SELECT group_session_status_id FROM group_session WHERE group_session_id=?", String.class, id).orElseThrow());
		});
	}

	@Test
	public void internalNotesAndCareResourceDeletionRequirePermissionAndAnAccessibleTarget() throws Exception {
		run((f, db) -> {
			CareResourceService service = f.real(CareResourceService.class);
			UUID owned = location(db, InstitutionId.COBALT);
			UUID foreign = location(db, InstitutionId.COBALT_IC);
			UpdateCareResourceLocationNoteRequest request = new UpdateCareResourceLocationNoteRequest();
			request.setCareResourceLocationId(owned);
			request.setInternalNotes("Updated");
			assertThrows(AuthorizationException.class, () -> service.updateCareResourceLocationNote(request, f.account));
			assertThrows(AuthorizationException.class, () -> service.deleteCareResourceLocation(owned, f.account));
			assertEquals("Original", db.queryForObject("SELECT internal_notes FROM care_resource_location WHERE care_resource_location_id=?", String.class, owned).orElseThrow());
			f.account.setAccountCapabilityTypeIdsAsString("[\"MHIC_RESOURCE_MANAGER\"]");
			request.setCareResourceLocationId(foreign);
			assertThrows(NotFoundException.class, () -> service.updateCareResourceLocationNote(request, f.account));
			assertThrows(NotFoundException.class, () -> service.deleteCareResourceLocation(foreign, f.account));
			UUID foreignResource = db.queryForObject("SELECT care_resource_id FROM care_resource_location WHERE care_resource_location_id=?", UUID.class, foreign).orElseThrow();
			assertThrows(NotFoundException.class, () -> service.deleteCareResource(foreignResource, f.account));
			assertFalse(db.queryForObject("SELECT deleted FROM care_resource_location WHERE care_resource_location_id=?", Boolean.class, foreign).orElseThrow());
			request.setCareResourceLocationId(owned);
			service.updateCareResourceLocationNote(request, f.account);
			assertEquals("Updated", db.queryForObject("SELECT internal_notes FROM care_resource_location WHERE care_resource_location_id=?", String.class, owned).orElseThrow());
			UUID ownedResource = db.queryForObject("SELECT care_resource_id FROM care_resource_location WHERE care_resource_location_id=?", UUID.class, owned).orElseThrow();
			assertTrue(service.deleteCareResource(ownedResource, f.account));
			assertTrue(db.queryForObject("SELECT deleted FROM care_resource_location WHERE care_resource_location_id=?", Boolean.class, owned).orElseThrow());
		});
	}

	@Test
	public void patientsAndForeignStaffCannotModifyReferralPackets() throws Exception {
		run((f, db) -> {
			CareResourceService service = f.real(CareResourceService.class);
			orderLookup(f, db);
			UUID packet = packet(db, InstitutionId.COBALT_IC);
			UUID location = location(db, InstitutionId.COBALT_IC);
			UUID link = link(db, packet, location, 7);
			UUID ownPacket = packet(db, InstitutionId.COBALT);
			db.execute("UPDATE patient_order SET patient_account_id=? WHERE patient_order_id=(SELECT patient_order_id FROM resource_packet WHERE resource_packet_id=?)", f.account.getAccountId(), ownPacket);
			CreateCareResourceLocationForResourcePacket selfRequest = new CreateCareResourceLocationForResourcePacket();
			selfRequest.setResourcePacketId(ownPacket);
			selfRequest.setCareResourceLocationId(location(db, InstitutionId.COBALT));
			assertThrows(AuthorizationException.class, () -> service.createCareResourceLocationForResourcePacket(selfRequest, f.account));
			CreateCareResourceLocationForResourcePacket create = new CreateCareResourceLocationForResourcePacket();
			create.setResourcePacketId(packet);
			create.setCareResourceLocationId(location);
			UpdateCareResourceLocationForResourcePacket reorder = new UpdateCareResourceLocationForResourcePacket();
			reorder.setDisplayOrder(0);
			for (RoleId role : List.of(RoleId.PATIENT, RoleId.MHIC, RoleId.ADMINISTRATOR)) {
				f.account.setRoleId(role);
				assertThrows(AuthorizationException.class, () -> service.createCareResourceLocationForResourcePacket(create, f.account));
				assertThrows(AuthorizationException.class, () -> service.updateCareResourceLocationFromResourcePacket(link, reorder, f.account));
				assertThrows(AuthorizationException.class, () -> service.deleteCareResourceLocationFromResourcePacket(link, f.account));
			}
			assertEquals(Integer.valueOf(7), db.queryForObject("SELECT display_order FROM resource_packet_care_resource_location WHERE resource_packet_care_resource_location_id=?", Integer.class, link).orElseThrow());
			assertEquals(Integer.valueOf(1), db.queryForObject("SELECT COUNT(*) FROM resource_packet_care_resource_location", Integer.class).orElseThrow());
		});
	}

	@Test
	public void authorizedPacketEditingOnlyReordersItsOwnPacketAndRecordsTheActualActor() throws Exception {
		run((f, db) -> {
			f.account.setRoleId(RoleId.MHIC);
			CareResourceService service = f.real(CareResourceService.class);
			orderLookup(f, db);
			UUID packet = packet(db, InstitutionId.COBALT);
			UUID unrelated = packet(db, InstitutionId.COBALT);
			UUID first = link(db, packet, location(db, InstitutionId.COBALT), 0);
			UUID second = link(db, packet, location(db, InstitutionId.COBALT), 1);
			UUID untouched = link(db, unrelated, location(db, InstitutionId.COBALT), 1);
			UpdateCareResourceLocationForResourcePacket reorder = new UpdateCareResourceLocationForResourcePacket();
			reorder.setDisplayOrder(0);
			service.updateCareResourceLocationFromResourcePacket(second, reorder, f.account);
			assertEquals(Integer.valueOf(1), db.queryForObject("SELECT display_order FROM resource_packet_care_resource_location WHERE resource_packet_care_resource_location_id=?", Integer.class, first).orElseThrow());
			assertEquals(Integer.valueOf(1), db.queryForObject("SELECT display_order FROM resource_packet_care_resource_location WHERE resource_packet_care_resource_location_id=?", Integer.class, untouched).orElseThrow());
			service.deleteCareResourceLocationFromResourcePacket(second, f.account);
			assertEquals(Integer.valueOf(0), db.queryForObject("SELECT display_order FROM resource_packet_care_resource_location WHERE resource_packet_care_resource_location_id=?", Integer.class, first).orElseThrow());
			assertEquals(Integer.valueOf(1), db.queryForObject("SELECT display_order FROM resource_packet_care_resource_location WHERE resource_packet_care_resource_location_id=?", Integer.class, untouched).orElseThrow());
			CreateCareResourceLocationForResourcePacket request = new CreateCareResourceLocationForResourcePacket();
			request.setResourcePacketId(packet);
			request.setCareResourceLocationId(location(db, InstitutionId.COBALT));
			request.setCreatedByAccountId(UUID.randomUUID());
			UUID added = service.createCareResourceLocationForResourcePacket(request, f.account);
			assertEquals(f.account.getAccountId(), db.queryForObject("SELECT created_by_account_id FROM resource_packet_care_resource_location WHERE resource_packet_care_resource_location_id=?", UUID.class, added).orElseThrow());
		});
	}

	@Test
	public void pageReorderingRejectsForeignAndMixedParentsBeforeAnyWrites() throws Exception {
		run((f, db) -> {
			f.account.setAccountCapabilityTypeIdsAsString("[\"PAGE_CREATOR\"]");
			PageService service = spy(f.construct(PageService.class));
			f.dependencies.put(PageService.class, service);
			UUID page = UUID.randomUUID();
			UUID otherPage = UUID.randomUUID();
			UUID foreignPage = UUID.randomUUID();
			db.execute("INSERT INTO page VALUES (?, 'COBALT'), (?, 'COBALT'), (?, 'COBALT_IC')", page, otherPage, foreignPage);
			doAnswer(call -> db.queryForObject("SELECT * FROM page WHERE page_id=? AND institution_id=?", Page.class, call.getArgument(0), call.getArgument(1)))
					.when(service).findPageById(any(), any(InstitutionId.class), eq(true));
			UUID ownSection = section(db, page, 9);
			UUID wrongParent = section(db, otherPage, 8);
			UUID foreignSection = section(db, foreignPage, 7);
			PageResource resource = f.construct(PageResource.class);
			for (UUID denied : List.of(wrongParent, foreignSection, UUID.randomUUID())) {
				assertThrows(AuthorizationException.class, () -> resource.updatePageSectionDisplayOrder(page,
						f.mapper.toJson(Map.of("pageSectionIds", List.of(ownSection, denied)))));
			}
			assertEquals(Integer.valueOf(9), db.queryForObject("SELECT display_order FROM page_section WHERE page_section_id=?", Integer.class, ownSection).orElseThrow());
			assertThrows(AuthorizationException.class, () -> resource.updatePageSectionDisplayOrder(page,
					f.mapper.toJson(Map.of("pageId", foreignPage, "institutionId", "COBALT_IC", "pageSectionIds", List.of(foreignSection)))));
			UUID ownRow = row(db, ownSection, 9);
			UUID wrongRow = row(db, wrongParent, 8);
			UUID foreignRow = row(db, foreignSection, 7);
			for (UUID denied : List.of(wrongRow, foreignRow, UUID.randomUUID())) {
				assertThrows(AuthorizationException.class, () -> resource.updatePageRowDisplayOrder(ownSection,
						f.mapper.toJson(Map.of("pageRowIds", List.of(ownRow, denied)))));
			}
			assertEquals(Integer.valueOf(9), db.queryForObject("SELECT display_order FROM page_row WHERE page_row_id=?", Integer.class, ownRow).orElseThrow());
			assertThrows(AuthorizationException.class, () -> resource.updatePageRowDisplayOrder(ownSection,
					f.mapper.toJson(Map.of("pageSectionId", foreignSection, "institutionId", "COBALT_IC", "pageRowIds", List.of(foreignRow)))));
			resource.updatePageSectionDisplayOrder(page, f.mapper.toJson(Map.of("pageSectionIds", List.of(ownSection))));
			resource.updatePageRowDisplayOrder(ownSection, f.mapper.toJson(Map.of("pageRowIds", List.of(ownRow))));
			assertEquals(Integer.valueOf(0), db.queryForObject("SELECT display_order FROM page_row WHERE page_row_id=?", Integer.class, ownRow).orElseThrow());
			assertEquals(Integer.valueOf(7), db.queryForObject("SELECT display_order FROM page_row WHERE page_row_id=?", Integer.class, foreignRow).orElseThrow());
		});
	}

	@Test
	public void followupsRequireAnAuthorizedClinicianAndScopedPatientAndProvider() throws Exception {
		run((f, db) -> {
			FollowupService service = f.real(FollowupService.class);
			Account patient = account(RoleId.PATIENT);
			com.cobaltplatform.api.model.db.Provider provider = new com.cobaltplatform.api.model.db.Provider();
			provider.setProviderId(UUID.randomUUID());
			provider.setInstitutionId(InstitutionId.COBALT);
			when(f.dependency(AccountService.class).findAccountById(patient.getAccountId())).thenReturn(Optional.of(patient));
			when(f.dependency(ProviderService.class).findProviderById(provider.getProviderId())).thenReturn(Optional.of(provider));
			CreateFollowupRequest request = new CreateFollowupRequest();
			request.setAccountId(patient.getAccountId());
			request.setProviderId(provider.getProviderId());
			request.setCreatedByAccountId(UUID.randomUUID());
			request.setFollowupDate(LocalDate.now().plusDays(1));
			request.setAppointmentReasonId(UUID.randomUUID());
			assertThrows(AuthorizationException.class, () -> service.createFollowup(request, f.account));
			f.account.setRoleId(RoleId.PROVIDER);
			f.account.setProviderId(provider.getProviderId());
			patient.setInstitutionId(InstitutionId.COBALT_IC);
			assertThrows(AuthorizationException.class, () -> service.createFollowup(request, f.account));
			patient.setInstitutionId(InstitutionId.COBALT);
			provider.setInstitutionId(InstitutionId.COBALT_IC);
			assertThrows(AuthorizationException.class, () -> service.createFollowup(request, f.account));
			assertEquals(Integer.valueOf(0), db.queryForObject("SELECT COUNT(*) FROM followup", Integer.class).orElseThrow());
			provider.setInstitutionId(InstitutionId.COBALT);
			UUID id = service.createFollowup(request, f.account);
			assertEquals(f.account.getAccountId(), db.queryForObject("SELECT created_by_account_id FROM followup WHERE followup_id=?", UUID.class, id).orElseThrow());
			f.account.setRoleId(RoleId.PATIENT);
			f.account.setProviderId(null);
			when(f.dependency(AvailabilityService.class).findCalendarPermissionByAccountId(provider.getProviderId(), f.account.getAccountId()))
					.thenReturn(Optional.of(CalendarPermission.CalendarPermissionId.MANAGER));
			service.createFollowup(request, f.account);
			when(f.dependency(AvailabilityService.class).findCalendarPermissionByAccountId(provider.getProviderId(), f.account.getAccountId()))
					.thenReturn(Optional.of(CalendarPermission.CalendarPermissionId.VIEWER));
			assertThrows(AuthorizationException.class, () -> service.createFollowup(request, f.account));
			assertEquals(Integer.valueOf(2), db.queryForObject("SELECT COUNT(*) FROM followup", Integer.class).orElseThrow());
		});
	}

	@Test
	public void checkInsRejectAnotherParticipantInstitutionAndRouteStudyBeforeMutation() throws Exception {
		run((f, db) -> {
			StudyService service = f.real(StudyService.class);
			UUID study = UUID.randomUUID();
			UUID checkIn = UUID.randomUUID();
			UUID action = UUID.randomUUID();
			db.execute("INSERT INTO account_check_in VALUES (?, ?, ?, 'COBALT', 'IN_PROGRESS', ?, ?)",
					checkIn, f.account.getAccountId(), study, LocalDateTime.now(f.account.getTimeZone()).minusHours(1), LocalDateTime.now(f.account.getTimeZone()).plusHours(1));
			db.execute("INSERT INTO account_check_in_action VALUES (?, ?, 'INCOMPLETE')", action, checkIn);
			UpdateCheckInAction request = new UpdateCheckInAction();
			request.setAccountCheckInActionId(action);
			request.setStudyId(study);
			request.setCheckInActionStatusId(CheckInActionStatus.CheckInActionStatusId.IN_PROGRESS);
			Account unrelated = account(RoleId.PATIENT);
			assertThrows(AuthorizationException.class, () -> service.updateAccountCheckInAction(unrelated, request));
			request.setStudyId(UUID.randomUUID());
			assertThrows(AuthorizationException.class, () -> service.updateAccountCheckInAction(f.account, request));
			request.setStudyId(study);
			f.account.setInstitutionId(InstitutionId.COBALT_IC);
			assertThrows(AuthorizationException.class, () -> service.updateAccountCheckInAction(f.account, request));
			assertEquals("INCOMPLETE", db.queryForObject("SELECT check_in_action_status_id FROM account_check_in_action WHERE account_check_in_action_id=?", String.class, action).orElseThrow());
			f.account.setInstitutionId(InstitutionId.COBALT);
			service.updateAccountCheckInAction(f.account, request);
			assertEquals("IN_PROGRESS", db.queryForObject("SELECT check_in_action_status_id FROM account_check_in_action WHERE account_check_in_action_id=?", String.class, action).orElseThrow());
		});
	}

	@Test
	public void recordingPreferencesRequireTheParticipantOrAnExplicitScopedStudyAdministrator() throws Exception {
		run((f, db) -> {
			StudyService service = f.real(StudyService.class);
			Account participant = account(RoleId.PATIENT);
			UUID studyId = UUID.randomUUID();
			db.execute("INSERT INTO study VALUES (?, 'COBALT')", studyId);
			db.execute("INSERT INTO account_study VALUES (?, ?, 'ORIGINAL')", participant.getAccountId(), studyId);
			when(f.dependency(AccountService.class).findAccountByUsernameAndAccountSourceId("participant", AccountSource.AccountSourceId.USERNAME, InstitutionId.COBALT)).thenReturn(Optional.of(participant));
			UpdateAccountStudyPreferences request = new UpdateAccountStudyPreferences();
			request.setInstitutionId(InstitutionId.COBALT);
			request.setStudyId(studyId);
			request.setUsername("participant");
			request.setRecordingPreferenceId(RecordingPreference.RecordingPreferenceId.values()[0]);
			assertThrows(AuthorizationException.class, () -> service.updateAccountStudyPreferences(f.account, request));
			f.account.setRoleId(RoleId.ADMINISTRATOR);
			assertThrows(AuthorizationException.class, () -> service.updateAccountStudyPreferences(f.account, request));
			assertEquals("ORIGINAL", db.queryForObject("SELECT recording_preference_id FROM account_study", String.class).orElseThrow());
			service.updateAccountStudyPreferences(participant, request);
			f.account.setAccountCapabilityTypeIdsAsString("[\"STUDY_ADMIN\"]");
			service.updateAccountStudyPreferences(f.account, request);
			f.account.setInstitutionId(InstitutionId.COBALT_IC);
			assertThrows(AuthorizationException.class, () -> service.updateAccountStudyPreferences(f.account, request));
			assertEquals(request.getRecordingPreferenceId().name(), db.queryForObject("SELECT recording_preference_id FROM account_study", String.class).orElseThrow());
		});
	}

	private UUID content(Database db, InstitutionId institution, boolean shared) {
		UUID id = UUID.randomUUID();
		db.execute("INSERT INTO content(content_id, owner_institution_id, shared_flag) VALUES (?,?,?)", id, institution, shared);
		return id;
	}

	private void contentLookup(Fixture f, Database db) {
		when(f.dependency(ContentService.class).findContentById(any(UUID.class)))
				.thenAnswer(call -> db.queryForObject("SELECT * FROM content WHERE content_id=?", Content.class, call.getArgument(0, UUID.class)));
	}

	private CreateContentRequest contentRequest() {
		CreateContentRequest request = new CreateContentRequest();
		request.setTitle("Synthetic content");
		request.setDescription("Synthetic description");
		request.setAuthor("Synthetic author");
		request.setContentTypeId(ContentType.ContentTypeId.ARTICLE);
		request.setSharedFlag(false);
		request.setPublishStartDate(LocalDate.now());
		request.setPublishRecurring(false);
		request.setContentVisibilityTypeId(ContentVisibilityType.ContentVisibilityTypeId.values()[0]);
		request.setContentAudienceTypeIds(Set.of(ContentAudienceType.ContentAudienceTypeId.values()[0]));
		return request;
	}

	private UUID location(Database db, InstitutionId institution) {
		UUID resource = UUID.randomUUID();
		UUID location = UUID.randomUUID();
		db.execute("INSERT INTO care_resource(care_resource_id) VALUES (?)", resource);
		db.execute("INSERT INTO care_resource_institution VALUES (?,?)", resource, institution);
		db.execute("INSERT INTO care_resource_location(care_resource_location_id,care_resource_id,internal_notes) VALUES (?,?,'Original')", location, resource);
		return location;
	}

	private UUID packet(Database db, InstitutionId institution) {
		UUID order = UUID.randomUUID();
		UUID packet = UUID.randomUUID();
		db.execute("INSERT INTO patient_order VALUES (?,?,?)", order, institution, UUID.randomUUID());
		db.execute("INSERT INTO resource_packet VALUES (?,?)", packet, order);
		return packet;
	}

	private void orderLookup(Fixture f, Database db) {
		when(f.dependency(PatientOrderService.class).findRawPatientOrderById(any(UUID.class)))
				.thenAnswer(call -> db.queryForObject("SELECT * FROM patient_order WHERE patient_order_id=?", RawPatientOrder.class, call.getArgument(0, UUID.class)));
	}

	private UUID link(Database db, UUID packet, UUID location, int order) {
		UUID id = UUID.randomUUID();
		db.execute("INSERT INTO resource_packet_care_resource_location VALUES (?,?,?,?,?,false)", id, packet, location, UUID.randomUUID(), order);
		return id;
	}

	private UUID section(Database db, UUID page, int order) {
		UUID id = UUID.randomUUID();
		db.execute("INSERT INTO page_section VALUES (?,?,?)", id, page, order);
		return id;
	}

	private UUID row(Database db, UUID section, int order) {
		UUID id = UUID.randomUUID();
		db.execute("INSERT INTO page_row VALUES (?,?,?)", id, section, order);
		return id;
	}

	private void installFixture(Connection connection) throws Exception {
		try (Statement statement = connection.createStatement()) {
			for (String ddl : List.of(
					"CREATE TABLE content(content_id uuid PRIMARY KEY, content_type_id text, title text, url text, duration_in_minutes integer, description text, author text, shared_flag boolean DEFAULT false, search_terms text, publish_start_date date, publish_end_date date, publish_recurring boolean, owner_institution_id text, date_created timestamp, file_upload_id uuid, image_file_upload_id uuid, content_visibility_type_id text, published boolean DEFAULT false, deleted_flag boolean DEFAULT false, content_status_id text DEFAULT 'LIVE')",
					"CREATE VIEW v_admin_content AS SELECT * FROM content",
					"CREATE TABLE activity_tracking(context jsonb, activity_action_id text, activity_type_id text)",
					"CREATE TABLE institution_content(institution_content_id uuid PRIMARY KEY, institution_id text, content_id uuid REFERENCES content)",
					"CREATE TABLE tag_content(tag_id text, content_id uuid REFERENCES content)",
					"CREATE TABLE content_audience(content_id uuid REFERENCES content, content_audience_type_id text, created_by_account_id uuid)",
					"CREATE TABLE group_session(group_session_id uuid PRIMARY KEY, institution_id text, submitter_account_id uuid, group_session_status_id text)",
					"CREATE TABLE care_resource(care_resource_id uuid PRIMARY KEY, deleted boolean DEFAULT false)",
					"CREATE TABLE care_resource_institution(care_resource_id uuid REFERENCES care_resource, institution_id text)",
					"CREATE VIEW v_care_resource_institution AS SELECT cr.*, ci.institution_id FROM care_resource cr JOIN care_resource_institution ci USING(care_resource_id)",
					"CREATE TABLE care_resource_location(care_resource_location_id uuid PRIMARY KEY, care_resource_id uuid REFERENCES care_resource, internal_notes text, deleted boolean DEFAULT false)",
					"CREATE VIEW v_care_resource_location_institution AS SELECT cl.*, ci.institution_id FROM care_resource_location cl JOIN care_resource_institution ci USING(care_resource_id) WHERE cl.deleted=false",
					"CREATE TABLE patient_order(patient_order_id uuid PRIMARY KEY, institution_id text, patient_account_id uuid)",
					"CREATE TABLE resource_packet(resource_packet_id uuid PRIMARY KEY, patient_order_id uuid REFERENCES patient_order)",
					"CREATE TABLE resource_packet_care_resource_location(resource_packet_care_resource_location_id uuid PRIMARY KEY, resource_packet_id uuid REFERENCES resource_packet, care_resource_location_id uuid REFERENCES care_resource_location, created_by_account_id uuid, display_order integer, deleted boolean DEFAULT false)",
					"CREATE TABLE page(page_id uuid PRIMARY KEY, institution_id text)",
					"CREATE TABLE page_section(page_section_id uuid PRIMARY KEY, page_id uuid REFERENCES page, display_order integer)",
					"CREATE TABLE page_row(page_row_id uuid PRIMARY KEY, page_section_id uuid REFERENCES page_section, display_order integer)",
					"CREATE VIEW v_page_section AS SELECT s.*, p.institution_id FROM page_section s JOIN page p USING(page_id)",
					"CREATE VIEW v_page_row AS SELECT r.*, s.institution_id FROM page_row r JOIN v_page_section s USING(page_section_id)",
					"CREATE TABLE followup(followup_id uuid PRIMARY KEY, provider_id uuid, account_id uuid, created_by_account_id uuid, appointment_reason_id uuid, followup_date date, comment text)",
					"CREATE TABLE study(study_id uuid PRIMARY KEY, institution_id text)",
					"CREATE TABLE account_study(account_id uuid, study_id uuid REFERENCES study, recording_preference_id text)",
					"CREATE TABLE account_check_in(account_check_in_id uuid PRIMARY KEY, account_id uuid, study_id uuid, institution_id text, check_in_status_id text, check_in_start_date_time timestamp, check_in_end_date_time timestamp)",
					"CREATE VIEW v_account_check_in AS SELECT * FROM account_check_in",
					"CREATE TABLE account_check_in_action(account_check_in_action_id uuid PRIMARY KEY, account_check_in_id uuid REFERENCES account_check_in, check_in_action_status_id text)",
					"CREATE VIEW v_account_check_in_action AS SELECT * FROM account_check_in_action"))
				statement.execute(ddl);
		}
	}
}
