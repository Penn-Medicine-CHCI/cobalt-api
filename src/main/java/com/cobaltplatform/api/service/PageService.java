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

package com.cobaltplatform.api.service;

import com.cobaltplatform.api.Configuration;
import com.cobaltplatform.api.model.api.request.CreateFileUploadRequest;
import com.cobaltplatform.api.model.api.request.CreatePageRequest;
import com.cobaltplatform.api.model.api.request.CreatePageRowCallToActionRequest;
import com.cobaltplatform.api.model.api.request.CreatePageRowColumnRequest;
import com.cobaltplatform.api.model.api.request.CreatePageRowContentRequest;
import com.cobaltplatform.api.model.api.request.CreatePageRowCustomOneColumnRequest;
import com.cobaltplatform.api.model.api.request.CreatePageRowCustomThreeColumnRequest;
import com.cobaltplatform.api.model.api.request.CreatePageRowCustomTwoColumnRequest;
import com.cobaltplatform.api.model.api.request.CreatePageRowGroupSessionRequest;
import com.cobaltplatform.api.model.api.request.CreatePageRowMailingListRequest;
import com.cobaltplatform.api.model.api.request.CreatePageRowRequest;
import com.cobaltplatform.api.model.api.request.CreatePageRowTagGroupRequest;
import com.cobaltplatform.api.model.api.request.CreatePageRowTagRequest;
import com.cobaltplatform.api.model.api.request.CreatePageSectionRequest;
import com.cobaltplatform.api.model.api.request.DuplicatePageRequest;
import com.cobaltplatform.api.model.api.request.FindPagesRequest;
import com.cobaltplatform.api.model.api.request.FindPublishedPagesRequest;
import com.cobaltplatform.api.model.api.request.UpdatePageHeroRequest;
import com.cobaltplatform.api.model.api.request.UpdatePageRowCallToActionRequest;
import com.cobaltplatform.api.model.api.request.UpdatePageRowColumnRequest;
import com.cobaltplatform.api.model.api.request.UpdatePageRowContentRequest;
import com.cobaltplatform.api.model.api.request.UpdatePageRowColumnDisplayOrderRequest;
import com.cobaltplatform.api.model.api.request.UpdatePageRowCustomOneColumnRequest;
import com.cobaltplatform.api.model.api.request.UpdatePageRowCustomThreeColumnRequest;
import com.cobaltplatform.api.model.api.request.UpdatePageRowCustomTwoColumnRequest;
import com.cobaltplatform.api.model.api.request.UpdatePageRowDisplayOrderRequest;
import com.cobaltplatform.api.model.api.request.UpdatePageRowGroupSessionRequest;
import com.cobaltplatform.api.model.api.request.UpdatePageRowMailingListRequest;
import com.cobaltplatform.api.model.api.request.UpdatePageRowRequest;
import com.cobaltplatform.api.model.api.request.UpdatePageRowTagGroupRequest;
import com.cobaltplatform.api.model.api.request.UpdatePageRowTagRequest;
import com.cobaltplatform.api.model.api.request.UpdatePageSectionDisplayOrderRequest;
import com.cobaltplatform.api.model.api.request.UpdatePageSectionRequest;
import com.cobaltplatform.api.model.api.request.UpdatePageSettingsRequest;
import com.cobaltplatform.api.model.db.Account;
import com.cobaltplatform.api.model.db.BackgroundColor.BackgroundColorId;
import com.cobaltplatform.api.model.db.Content;
import com.cobaltplatform.api.model.db.ContentStatus.ContentStatusId;
import com.cobaltplatform.api.model.db.GroupSession;
import com.cobaltplatform.api.model.db.GroupSessionStatus.GroupSessionStatusId;
import com.cobaltplatform.api.model.db.Institution.InstitutionId;
import com.cobaltplatform.api.model.db.Page;
import com.cobaltplatform.api.model.db.PageGroup;
import com.cobaltplatform.api.model.db.PageGroupEmailContent;
import com.cobaltplatform.api.model.db.PageGroupEmailGroupSession;
import com.cobaltplatform.api.model.db.PageRow;
import com.cobaltplatform.api.model.db.PageRowPadding.PageRowPaddingId;
import com.cobaltplatform.api.model.db.PageRowCallToAction;
import com.cobaltplatform.api.model.db.PageRowColumn;
import com.cobaltplatform.api.model.db.PageRowColumnContentOrder.PageRowColumnContentOrderId;
import com.cobaltplatform.api.model.db.PageRowContent;
import com.cobaltplatform.api.model.db.PageRowGroupSession;
import com.cobaltplatform.api.model.db.PageRowMailingList;
import com.cobaltplatform.api.model.db.PageRowTag;
import com.cobaltplatform.api.model.db.PageRowTagGroup;
import com.cobaltplatform.api.model.db.PageSection;
import com.cobaltplatform.api.model.db.PageStatus.PageStatusId;
import com.cobaltplatform.api.model.db.PageLocation;
import com.cobaltplatform.api.model.db.PageLocation.PageLocationId;
import com.cobaltplatform.api.model.db.RowType.RowTypeId;
import com.cobaltplatform.api.model.db.SiteLocation.SiteLocationId;
import com.cobaltplatform.api.model.db.TagGroup;
import com.cobaltplatform.api.model.service.FileUploadResult;
import com.cobaltplatform.api.model.service.FindResult;
import com.cobaltplatform.api.model.service.NavigationItem;
import com.cobaltplatform.api.model.service.PageSiteLocation;
import com.cobaltplatform.api.model.service.PageUrlValidationResult;
import com.cobaltplatform.api.model.service.PageWithTotalCount;
import com.cobaltplatform.api.util.Formatter;
import com.cobaltplatform.api.util.ValidationException;
import com.cobaltplatform.api.util.ValidationException.FieldError;
import com.cobaltplatform.api.util.ValidationUtility;
import com.cobaltplatform.api.util.WebUtility;
import com.cobaltplatform.api.util.db.DatabaseProvider;
import com.lokalized.Strings;
import com.pyranid.Database;
import com.soklet.web.exception.NotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import javax.annotation.concurrent.ThreadSafe;
import javax.inject.Inject;
import javax.inject.Provider;
import javax.inject.Singleton;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.cobaltplatform.api.util.ValidationUtility.isValidUUID;
import static com.cobaltplatform.api.util.ValidationUtility.isValidUrlSubdirectory;
import static java.lang.String.format;
import static java.util.Objects.requireNonNull;
import static org.apache.commons.lang3.StringUtils.trimToEmpty;
import static org.apache.commons.lang3.StringUtils.trimToNull;

/**
 * @author Transmogrify, LLC.
 */
@Singleton
@ThreadSafe
public class PageService {
	@Nonnull
	private static final Pattern PAGE_BUILDER_HTML_TAG_PATTERN = Pattern.compile("<[^>]*>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
	@Nonnull
	private static final Pattern PAGE_BUILDER_HTML_WHITESPACE_ENTITY_PATTERN = Pattern.compile("&(?:nbsp|#160|#xA0);", Pattern.CASE_INSENSITIVE);
	@Nonnull
	private final DatabaseProvider databaseProvider;
	@Nonnull
	private final Configuration configuration;
	@Nonnull
	private final Strings strings;
	@Nonnull
	private final Provider<SystemService> systemServiceProvider;
	@Nonnull
	private final Provider<AccountService> accountServiceProvider;
	@Nonnull
	private final Logger logger;
	@Nonnull
	private final Formatter formatter;

	@Inject
	public PageService(@Nonnull DatabaseProvider databaseProvider,
										 @Nonnull Configuration configuration,
										 @Nonnull Provider<SystemService> systemServiceProvider,
										 @Nonnull Provider<AccountService> accountServiceProvider,
										 @Nonnull Strings strings,
										 @Nonnull Formatter formatter) {
		requireNonNull(databaseProvider);
		requireNonNull(configuration);
		requireNonNull(systemServiceProvider);
		requireNonNull(accountServiceProvider);
		requireNonNull(strings);
		requireNonNull(formatter);

		this.databaseProvider = databaseProvider;
		this.configuration = configuration;
		this.systemServiceProvider = systemServiceProvider;
		this.accountServiceProvider = accountServiceProvider;
		this.strings = strings;
		this.formatter = formatter;
		this.logger = LoggerFactory.getLogger(getClass());
	}

	@Nonnull
	public Optional<Page> findPageByPageRowId(@Nonnull UUID pageRowId) {
		requireNonNull(pageRowId);

		return getDatabase().queryForObject("""
				SELECT *
				FROM v_page vp
				WHERE vp.page_id =
				(SELECT ps.page_id
				FROM page_section ps, page_row pr
				WHERE ps.page_section_id = pr.page_section_id
				AND pr.page_row_id = ?)""", Page.class, pageRowId);
	}

	@Nonnull
	public Optional<Page> findPageById(@Nullable Object pageIdentifier,
																		 @Nullable InstitutionId institutionId,
																		 @Nullable Boolean includeUnpublished) {
		requireNonNull(pageIdentifier);
		requireNonNull(institutionId);
		requireNonNull(includeUnpublished);

		if (pageIdentifier == null || institutionId == null)
			return Optional.empty();
		Page page = null;
		UUID pageId = null;

		if (pageIdentifier instanceof UUID)
			pageId = (UUID) pageIdentifier;
		else if (pageIdentifier instanceof String && ValidationUtility.isValidUUID((String) pageIdentifier))
			pageId = UUID.fromString((String) pageIdentifier);

		StringBuilder query = new StringBuilder("SELECT * FROM v_page WHERE institution_id =? ");
		List<Object> parameters = new ArrayList<>();
		parameters.add(institutionId);

		if (!includeUnpublished) {
			query.append("AND page_status_id = ? ");
			parameters.add(PageStatusId.LIVE);
		}

		if (pageId != null) {
			query.append("AND page_id = ? ");
			parameters.add(pageId);
		} else if (pageIdentifier instanceof String) {
			query.append("AND url_name = ? ");
			parameters.add(pageIdentifier);
		}

		page = getDatabase().queryForObject(query.toString(), Page.class, parameters.toArray()).orElse(null);

		if (page == null)
			return Optional.empty();

		return Optional.of(page);
	}

	@Nonnull
	public Optional<Page> findPageEditingCopy(@Nonnull UUID parentPageId,
			@Nonnull UUID createdByAccountId, @Nonnull InstitutionId institutionId) {
		requireNonNull(parentPageId);
		requireNonNull(createdByAccountId);
		requireNonNull(institutionId);

		return getDatabase().queryForObject("""
				SELECT editing.*
				FROM v_page editing
				JOIN v_page published ON published.page_id = editing.parent_page_id
				  AND published.institution_id = editing.institution_id
				  AND published.page_group_id = editing.page_group_id
				  AND published.page_status_id = 'LIVE'
				  AND published.published_date = editing.published_date
				WHERE editing.parent_page_id = ?
				AND editing.created_by_account_id = ?
				AND editing.institution_id = ?
				AND editing.page_status_id = ?
				ORDER BY editing.last_updated DESC, editing.created DESC, editing.page_id
				LIMIT 1
				""", Page.class, parentPageId, createdByAccountId, institutionId, PageStatusId.COPY_FOR_EDITING);
	}

	@Nonnull
	public Optional<PageGroup> findPageGroupById(@Nullable UUID pageGroupId) {
		if (pageGroupId == null)
			return Optional.empty();

		return getDatabase().queryForObject("""
				SELECT *
				FROM page_group
				WHERE page_group_id=?
				""", PageGroup.class, pageGroupId);
	}

	@Nonnull
	public List<PageGroupEmailGroupSession> findPageGroupEmailGroupSessionsByPageGroupId(@Nullable UUID pageGroupId) {
		if (pageGroupId == null)
			return List.of();

		return getDatabase().queryForList("""
				SELECT *
				FROM page_group_email_group_session
				WHERE page_group_id = ?
				ORDER BY display_order ASC
				""", PageGroupEmailGroupSession.class, pageGroupId);
	}

	@Nonnull
	public List<GroupSession> findHighlightedGroupSessionsByPageGroupId(@Nullable UUID pageGroupId,
																														 @Nullable Boolean includeOnlyAdded) {
		requireNonNull(includeOnlyAdded);

		if (pageGroupId == null)
			return List.of();

		List<Object> parameters = new ArrayList<>();
		StringBuilder query = new StringBuilder("""
				SELECT vgs.*
				FROM page_group_email_group_session pgegs, v_group_session vgs
				WHERE pgegs.group_session_id = vgs.group_session_id
				AND pgegs.page_group_id = ?
				""");

		parameters.add(pageGroupId);

		if (includeOnlyAdded) {
			query.append(" AND group_session_status_id = ? ");
			parameters.add(GroupSessionStatusId.ADDED);
		}

		query.append(" ORDER BY pgegs.display_order");

		return getDatabase().queryForList(query.toString(), GroupSession.class, parameters.toArray());
	}

	@Nonnull
	public List<PageGroupEmailContent> findPageGroupEmailContentByPageGroupId(@Nullable UUID pageGroupId) {
		if (pageGroupId == null)
			return List.of();

		return getDatabase().queryForList("""
				SELECT *
				FROM page_group_email_content
				WHERE page_group_id = ?
				ORDER BY display_order ASC
				""", PageGroupEmailContent.class, pageGroupId);
	}

	@Nonnull
	public List<Content> findHighlightedContentByPageGroupId(@Nullable UUID pageGroupId,
																											 @Nullable Boolean includeOnlyLive) {
		requireNonNull(includeOnlyLive);

		if (pageGroupId == null)
			return List.of();

		List<Object> parameters = new ArrayList<>();
		StringBuilder query = new StringBuilder("""
				SELECT vac.*
				FROM page_group_email_content pgec, v_admin_content vac
				WHERE pgec.content_id = vac.content_id
				AND pgec.page_group_id = ?
				""");

		parameters.add(pageGroupId);

		if (includeOnlyLive) {
			query.append(" AND content_status_id = ? ");
			parameters.add(ContentStatusId.LIVE);
		}

		query.append(" ORDER BY pgec.display_order");

		return getDatabase().queryForList(query.toString(), Content.class, parameters.toArray());
	}

	@Nonnull
	private Boolean hasAccessToPage(@Nonnull UUID pageId,
																	@Nonnull InstitutionId institutionId) {
		Optional<Page> page = findPageById(pageId, institutionId, true);

		return page.isPresent();
	}

	@Nonnull
	private void validatePublishedPage(@Nonnull UUID pageId,
														 @Nonnull InstitutionId institutionId) {
		requireNonNull(pageId);
		requireNonNull(institutionId);

		ValidationException validationException = new ValidationException();
		Optional<Page> page = findPageById(pageId, institutionId, true);

		if (!page.isPresent())
			throw new NotFoundException();

		String pageHeadline = trimToNull(page.get().getHeadline());
		String pageDescription = trimToNull(page.get().getDescription());
		UUID pageImageFileUploadId = page.get().getImageFileUploadId();
		Map<String, Object> metadata = new HashMap<>();

		if (pageHeadline == null)
			validationException.add(new FieldError("pageHeadline", getStrings().get(format("A Headline is required for Page %s.\n", page.get().getName()))));
		if (pageDescription == null)
			validationException.add(new FieldError("pageDescription", getStrings().get(format("A Description is required for Page %s.\n", page.get().getName()))));
		if (pageImageFileUploadId == null)
			validationException.add(new FieldError("pageImageFileUploadId", getStrings().get(format("An Image is required for Page %s.\n", page.get().getName()))));

		if (validationException.hasErrors()) {
			metadata.put("pageId", pageId);
		}

		List<PageSection> pageSections = findPageSectionsByPageId(pageId, institutionId);

		if (pageSections.size() == 0)
			validationException.add(new FieldError("pageSection", getStrings().get(format("At least one section is required for Page %s.\n", page.get().getName()))));

		for (PageSection pageSection : pageSections) {
			//Name and background color are required when creating or updating a page section so no need to validate them
			List<PageRow> pageRows = findPageRowsBySectionId(pageSection.getPageSectionId(), institutionId);

			for (PageRow pageRow : pageRows) {
				int errorCountBeforeRow = validationException.getGlobalErrors().size() + validationException.getFieldErrors().size();
				RowTypeId rowTypeId = pageRow.getRowTypeId();

				// Custom rows may retain intentionally unused columns. They do not add requirements beyond
				// the page-level headline, description, and image needed for publication.
				if (rowTypeId.equals(RowTypeId.CUSTOM_ROW))
					continue;

				if (rowTypeId.equals(RowTypeId.RESOURCES)) {
					if (findPageRowContentByPageRowId(pageRow.getPageRowId()).isEmpty())
						validationException.add(new FieldError("pageRow", getStrings().get(format("At least one Resource is required for the Resource row in Section %s.\n", pageSection.getName()))));
				} else if (rowTypeId.equals(RowTypeId.GROUP_SESSIONS)) {
					if (findPageRowGroupSessionByPageRowId(pageRow.getPageRowId()).isEmpty())
						validationException.add(new FieldError("pageRow", getStrings().get(format("At least one Group Session is required for the Group Sessions row in Section %s.\n", pageSection.getName()))));
				} else if (rowTypeId.equals(RowTypeId.ONE_COLUMN_IMAGE)
						|| rowTypeId.equals(RowTypeId.ONE_COLUMN_IMAGE_RIGHT)
						|| rowTypeId.equals(RowTypeId.TWO_COLUMN_IMAGE)
						|| rowTypeId.equals(RowTypeId.THREE_COLUMN_IMAGE)) {
					int requiredColumnCount = rowTypeId.equals(RowTypeId.THREE_COLUMN_IMAGE) ? 3
							: rowTypeId.equals(RowTypeId.TWO_COLUMN_IMAGE) ? 2 : 1;
					validateRequiredPageRowColumns(pageRow, pageSection, requiredColumnCount, true, validationException);
				} else if (rowTypeId.equals(RowTypeId.ONE_COLUMN_TEXT) || rowTypeId.equals(RowTypeId.TWO_COLUMN_TEXT)) {
					int requiredColumnCount = rowTypeId.equals(RowTypeId.TWO_COLUMN_TEXT) ? 2 : 1;
					validateRequiredPageRowColumns(pageRow, pageSection, requiredColumnCount, false, validationException);
				} else if (rowTypeId.equals(RowTypeId.CALL_TO_ACTION_BLOCK)
						|| rowTypeId.equals(RowTypeId.CALL_TO_ACTION_FULL_WIDTH)) {
					validateCallToActionPageRow(pageRow, pageSection, validationException);
				}

				int errorCountAfterRow = validationException.getGlobalErrors().size() + validationException.getFieldErrors().size();

				if (errorCountAfterRow > errorCountBeforeRow && metadata.isEmpty()) {
					metadata.put("sectionId", pageSection.getPageSectionId());
					metadata.put("rowId", pageRow.getPageRowId());
				}
			}
		}

		validationException.setMetadata(metadata);

		if (validationException.hasErrors())
			throw validationException;
	}

	@Nonnull
	private void validateRequiredPageRowColumns(@Nonnull PageRow pageRow,
																						 @Nonnull PageSection pageSection,
																						 @Nonnull Integer requiredColumnCount,
																						 @Nonnull Boolean imageRequired,
																						 @Nonnull ValidationException validationException) {
		requireNonNull(pageRow);
		requireNonNull(pageSection);
		requireNonNull(requiredColumnCount);
		requireNonNull(imageRequired);
		requireNonNull(validationException);

		for (int columnIndex = 0; columnIndex < requiredColumnCount; columnIndex++) {
			Optional<PageRowColumn> pageRowColumn = findPageRowColumnByPageRowIdAndDisplayOrder(pageRow.getPageRowId(), columnIndex);

			if (pageRowColumn.isEmpty())
				throw new IllegalStateException(format("Page row ID %s of type %s is missing required column %s",
						pageRow.getPageRowId(), pageRow.getRowTypeId(), columnIndex + 1));

			if (imageRequired)
				validateImagePageRowColumn(pageRowColumn.get(), pageSection, validationException);
			else
				validateTextPageRowColumn(pageRowColumn.get(), pageSection, validationException);
		}
	}

	@Nonnull
	private void validateImagePageRowColumn(@Nonnull PageRowColumn pageRowColumn,
																				 @Nonnull PageSection pageSection,
																				 @Nonnull ValidationException validationException) {
		requireNonNull(pageRowColumn);
		requireNonNull(pageSection);
		requireNonNull(validationException);

		String pageSectionName = pageSection.getName();
		Integer itemNumber = pageRowColumn.getColumnDisplayOrder() + 1;

		if (isPublishableImagePageRowColumn(pageRowColumn))
			return;

		if (!hasMeaningfulPageBuilderText(pageRowColumn.getHeadline()))
			validationException.add(new FieldError("headline", getStrings().get(format("A Headline is required for Item %s in the Content Row in Section %s.\n", itemNumber, pageSectionName))));
		if (!hasMeaningfulPageBuilderText(pageRowColumn.getDescription()))
			validationException.add(new FieldError("description", getStrings().get(format("A Description is required for Item %s in the Content Row in Section %s.\n", itemNumber, pageSectionName))));
		if (Boolean.TRUE.equals(pageRowColumn.getUsePlaceholderImage()))
			validationException.add(new FieldError("imageFileUploadId", getStrings().get(format("Replace the placeholder image for Item %s in the Content Row in Section %s.\n", itemNumber, pageSectionName))));
		else if (pageRowColumn.getImageFileUploadId() == null)
			validationException.add(new FieldError("imageFileUploadId", getStrings().get(format("An Image is required for Item %s in the Content Row in Section %s.\n", itemNumber, pageSectionName))));
	}

	@Nonnull
	private void validateTextPageRowColumn(@Nonnull PageRowColumn pageRowColumn,
																				@Nonnull PageSection pageSection,
																				@Nonnull ValidationException validationException) {
		requireNonNull(pageRowColumn);
		requireNonNull(pageSection);
		requireNonNull(validationException);

		if (!hasMeaningfulPageBuilderText(pageRowColumn.getHeadline())
				&& !hasMeaningfulPageBuilderText(pageRowColumn.getDescription())) {
			Integer itemNumber = pageRowColumn.getColumnDisplayOrder() + 1;
			validationException.add(new FieldError("description", getStrings().get(format("A Headline or Description is required for Item %s in the Text Row in Section %s.\n",
					itemNumber, pageSection.getName()))));
		}
	}

	static boolean isPublishableImagePageRowColumn(@Nonnull PageRowColumn pageRowColumn) {
		requireNonNull(pageRowColumn);

		return hasMeaningfulPageBuilderText(pageRowColumn.getHeadline())
				&& hasMeaningfulPageBuilderText(pageRowColumn.getDescription())
				&& pageRowColumn.getImageFileUploadId() != null
				&& !Boolean.TRUE.equals(pageRowColumn.getUsePlaceholderImage());
	}

	@Nonnull
	private void validateCallToActionPageRow(@Nonnull PageRow pageRow,
																					 @Nonnull PageSection pageSection,
																					 @Nonnull ValidationException validationException) {
		requireNonNull(pageRow);
		requireNonNull(pageSection);
		requireNonNull(validationException);

		Optional<PageRowCallToAction> pageRowCallToAction = findPageRowCallToActionByRowId(pageRow.getPageRowId());

		if (pageRowCallToAction.isEmpty()) {
			validationException.add(new FieldError("pageRowCallToAction", getStrings().get(format("Call-to-Action content is required for the row in Section %s.\n", pageSection.getName()))));
			return;
		}

		PageRowCallToAction callToAction = pageRowCallToAction.get();

		if (!hasMeaningfulPageBuilderText(callToAction.getHeadline()))
			validationException.add(new FieldError("headline", getStrings().get(format("A Headline is required for the Call-to-Action row in Section %s.\n", pageSection.getName()))));
		if (!hasMeaningfulPageBuilderText(callToAction.getButtonText()))
			validationException.add(new FieldError("buttonText", getStrings().get(format("Button text is required for the Call-to-Action row in Section %s.\n", pageSection.getName()))));
		if (trimToNull(callToAction.getButtonUrl()) == null)
			validationException.add(new FieldError("buttonUrl", getStrings().get(format("A Button URL is required for the Call-to-Action row in Section %s.\n", pageSection.getName()))));
		else if (!isValidPageCallToActionUrl(callToAction.getButtonUrl()))
			validationException.add(new FieldError("buttonUrl", getStrings().get(format("The Button URL for the Call-to-Action row in Section %s must be an HTTP(S) URL or a same-origin relative URL.\n", pageSection.getName()))));
	}

	static boolean hasMeaningfulPageBuilderText(@Nullable String value) {
		String normalizedValue = trimToNull(value);

		if (normalizedValue == null)
			return false;

		String textOnlyValue = PAGE_BUILDER_HTML_TAG_PATTERN.matcher(normalizedValue).replaceAll("");
		textOnlyValue = PAGE_BUILDER_HTML_WHITESPACE_ENTITY_PATTERN.matcher(textOnlyValue).replaceAll(" ");
		return textOnlyValue.codePoints().anyMatch(codePoint -> !Character.isWhitespace(codePoint)
				&& !Character.isSpaceChar(codePoint)
				&& codePoint != 0x200B
				&& codePoint != 0xFEFF);
	}

	static boolean isValidPageCallToActionUrl(@Nullable String value) {
		String buttonUrl = trimToNull(value);

		if (buttonUrl == null || buttonUrl.indexOf('\\') >= 0)
			return false;

		for (int index = 0; index < buttonUrl.length(); index++) {
			if (Character.isISOControl(buttonUrl.charAt(index)))
				return false;
		}

		try {
			URI uri = new URI(buttonUrl);

			if (uri.isAbsolute()) {
				String scheme = uri.getScheme();
				boolean supportedScheme = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
				return supportedScheme && trimToNull(uri.getRawAuthority()) != null;
			}

			// Protocol-relative URLs navigate away from the current origin and are intentionally not supported.
			return uri.getRawAuthority() == null && !buttonUrl.startsWith("//");
		} catch (URISyntaxException e) {
			return false;
		}
	}

	@Nonnull
	public UUID createPage(@Nonnull CreatePageRequest request) {
		requireNonNull(request);

		String name = trimToNull(request.getName());
		String urlName = trimToNull(WebUtility.normalizeUrlName(request.getUrlName()).orElse(null));
		String headline = trimToNull(request.getHeadline());
		String description = trimToNull(request.getDescription());
		UUID imageFileUploadId = request.getImageFileUploadId();
		String imageAltText = trimToNull(request.getImageAltText());
		UUID pageId = UUID.randomUUID();
		UUID createdByAccountId = request.getCreatedByAccountId();
		InstitutionId institutionId = request.getInstitutionId();
		Instant publishedDate = null;
		PageLocationId pageLocationId = request.getPageLocationId() == null ? PageLocationId.UNCATEGORIZED : request.getPageLocationId();
		ValidationException validationException = new ValidationException();

		if (name == null)
			validationException.add(new FieldError("name", getStrings().get("Name is required.")));
		else if (nameExistsForInstitutionId(name, institutionId, null))
			validationException.add(new FieldError("name", getStrings().get("Name already exists.")));

		if (institutionId == null)
			validationException.add(new FieldError("institutionId", getStrings().get("Institution is required.")));

		if (urlName == null)
			validationException.add(new FieldError("urlName", getStrings().get("Friendly URL name is required.")));
		else if (WebUtility.urlNameContainsIllegalCharacters(urlName) || !isValidUrlSubdirectory(urlName))
			validationException.add(new FieldError("urlName", getStrings().get("Not a valid Friendly URL")));
		else if (urlNameExistsForInstitutionId(urlName, institutionId, pageId))
			validationException.add(new FieldError("urlName", getStrings().get("Friendly URL name is already in use.")));

		if (validationException.hasErrors())
			throw validationException;

		UUID pageGroupId = UUID.randomUUID();
		createPageGroupIfMissing(pageGroupId);

		getDatabase().execute("""
						INSERT INTO page
						  (page_id, name, url_name, page_status_id, headline, description, image_file_upload_id, image_alt_text, 
						  published_date, institution_id, created_by_account_id, page_group_id, page_location_id)
						VALUES
						  (?,?,?,?,?,?,?,?,?,?,?,?,?)
						""", pageId, name, urlName, PageStatusId.DRAFT, headline, description, imageFileUploadId, imageAltText,
				publishedDate, institutionId, createdByAccountId, pageGroupId, pageLocationId);

		createDefaultPageSection(pageId, createdByAccountId);

		return pageId;
	}

	@Nonnull
	private UUID createDefaultPageSection(@Nonnull UUID pageId,
																				@Nullable UUID createdByAccountId) {
		requireNonNull(pageId);

		UUID pageSectionId = UUID.randomUUID();

		getDatabase().execute("""
				INSERT INTO page_section
				  (page_section_id, page_id, name, headline, description, background_color_id, created_by_account_id, display_order)
				VALUES
				  (?, ?, 'Content', NULL, NULL, ?, ?, 0)
				""", pageSectionId, pageId, BackgroundColorId.WHITE, createdByAccountId);

		return pageSectionId;
	}

	@Nonnull
	public UUID updatePageHero(@Nonnull UpdatePageHeroRequest request) {
		requireNonNull(request);

		String headline = trimToNull(request.getHeadline());
		String description = trimToNull(request.getDescription());
		String imageFileUploadIdString = request.getImageFileUploadId();
		String imageAltText = trimToNull(request.getImageAltText());
		UUID pageId = request.getPageId();
		InstitutionId institutionId = request.getInstitutionId();
		UUID imageFileUploadId = null;
		ValidationException validationException = new ValidationException();

		if (!hasAccessToPage(pageId, institutionId))
			validationException.add(new FieldError("page", getStrings().get("You do not have permission to update this page.")));

		if (validationException.hasErrors())
			throw validationException;

		if (isValidUUID(imageFileUploadIdString))
			imageFileUploadId = UUID.fromString(imageFileUploadIdString);

		getDatabase().execute("""
				UPDATE page SET
				  headline=?, description=?, image_file_upload_id=?, image_alt_text=?
				WHERE page_id=?   
				""", headline, description, imageFileUploadId, imageAltText, pageId);

		return pageId;
	}

	@Nonnull
	public UUID publishPage(@Nonnull UUID pageId,
													@Nonnull InstitutionId institutionId) {
		requireNonNull(pageId);
		requireNonNull(institutionId);

		lockPageForPublicationChange(pageId, institutionId);
		Optional<Page> page = findPageById(pageId, institutionId, true);
		ValidationException validationException = new ValidationException();

		if (!page.isPresent())
			validationException.add(new FieldError("page", getStrings().get("Could not find page to publish.")));
		else {
			Optional<Page> livePage = getDatabase().queryForObject("""
					SELECT *
					FROM v_page
					WHERE page_group_id = ?
					AND page_status_id = ? 
					""", Page.class, page.get().getPageGroupId(), PageStatusId.LIVE);
			if (livePage.isPresent()
					&& page.get().getParentPageId() != null
					&& !Objects.equals(livePage.get().getPageId(), page.get().getParentPageId())) {
				Optional<Account> account = getAccountService().findAccountById(livePage.get().getCreatedByAccountId());
				validationException.add(new FieldError("page", getStrings().get(
						format("Could not publish this page because there is a more recent version of this page published by %s on %s. Please close this window and re-edit the page.", account.get().getDisplayName(),
								formatter.formatTimestampDescription(livePage.get().getLastUpdated())))));
			} else if (page.get().getPageStatusId() == PageStatusId.COPY_FOR_EDITING
					&& !isCurrentPageEditingCopy(pageId, institutionId)) {
				validationException.add(new FieldError("page", getStrings().get(
						"Could not publish this page because its published version has changed. Please close this window and re-edit the page.")));
			}
		}

		if (validationException.hasErrors())
			throw validationException;

		validatePublishedPage(pageId, institutionId);

		//If one exists, update the parent page to draft and delete it
		if (page.get().getParentPageId() != null)
			getDatabase().execute("""
					UPDATE page 
					SET page_status_id = ?, deleted_flag=true, url_name=?
					WHERE page_id = ?
					AND institution_id = ?""", PageStatusId.DRAFT, format("%s-%s", page.get().getUrlName(), UUID.randomUUID()), page.get().getParentPageId(), institutionId);

		getDatabase().execute("""
				UPDATE page SET
				page_status_id=?, published_date=NOW(), has_been_published=TRUE
				WHERE page_id = ?
				AND institution_id = ?
				""", PageStatusId.LIVE, pageId, institutionId);

		return pageId;
	}

	@Nonnull
	public UUID unpublishPage(@Nonnull UUID pageId,
														@Nonnull InstitutionId institutionId) {
		requireNonNull(pageId);
		requireNonNull(institutionId);

		lockPageForPublicationChange(pageId, institutionId);
		UUID pageIdToUpdate = pageId;
		Optional<Page> page = findPageById(pageId, institutionId, true);
		ValidationException validationException = new ValidationException();

		if (!hasAccessToPage(pageId, institutionId))
			validationException.add(new FieldError("page", getStrings().get("You do not have permission to unpublish this page.")));

		if (!page.isPresent())
			validationException.add(new FieldError("page", getStrings().get("Could not find published page to unpublish.")));
		else if (page.get().getPageStatusId() == PageStatusId.COPY_FOR_EDITING
				&& !isCurrentPageEditingCopy(pageId, institutionId))
			validationException.add(new FieldError("page", getStrings().get(
					"Could not unpublish this page because its published version has changed. Please close this window and re-edit the page.")));

		if (validationException.hasErrors())
			throw validationException;

		if (page.get().getPageStatusId().equals(PageStatusId.COPY_FOR_EDITING))
			pageIdToUpdate = page.get().getParentPageId();

		getDatabase().execute("""
				UPDATE page SET
				page_status_id=?,
				published_date=null
				WHERE page_id=?
				AND institution_id = ?
				""", PageStatusId.DRAFT, pageIdToUpdate, institutionId);

		// Copies retain their saved content, but no longer belong to a current publication.
		// Explicit invalidation also handles republishing within the same transaction, where NOW() is unchanged.
		getDatabase().execute("""
				UPDATE page SET published_date = NULL
				WHERE parent_page_id = ? AND institution_id = ?
				AND page_status_id = ? AND deleted_flag = FALSE
				""", pageIdToUpdate, institutionId, PageStatusId.COPY_FOR_EDITING);

		return pageId;
	}

	private void lockPageForPublicationChange(@Nonnull UUID pageId, @Nonnull InstitutionId institutionId) {
		// Use the same parent lock as editing-copy creation and live settings saves.
		getDatabase().queryForObject("""
				SELECT page_id FROM page
				WHERE page_id = (
				  SELECT CASE WHEN page_status_id = 'COPY_FOR_EDITING' THEN parent_page_id ELSE page_id END
				  FROM page WHERE page_id = ? AND institution_id = ? AND deleted_flag = FALSE
				) AND institution_id = ?
				FOR UPDATE
				""", UUID.class, pageId, institutionId, institutionId);
	}

	private boolean isCurrentPageEditingCopy(@Nonnull UUID pageId, @Nonnull InstitutionId institutionId) {
		// Compare the full database timestamps; Page exposes only the calendar date.
		return getDatabase().queryForObject("""
				SELECT EXISTS (
				  SELECT 1 FROM v_page editing
				  JOIN v_page published ON published.page_id = editing.parent_page_id
				    AND published.institution_id = editing.institution_id
				    AND published.page_group_id = editing.page_group_id
				    AND published.page_status_id = 'LIVE'
				    AND published.published_date = editing.published_date
				  WHERE editing.page_id = ? AND editing.institution_id = ?
				    AND editing.page_status_id = 'COPY_FOR_EDITING'
				)
				""", Boolean.class, pageId, institutionId).orElse(false);
	}

	@Nonnull
	public PageUrlValidationResult findPageUrlValidationResults(@Nonnull String urlName,
																															@Nonnull InstitutionId institutionId,
																															@Nullable UUID pageId) {
		requireNonNull(urlName);
		requireNonNull(institutionId);

		PageUrlValidationResult result = new PageUrlValidationResult();

		boolean urlNameContainsIllegalCharacters = WebUtility.urlNameContainsIllegalCharacters(urlName.trim());
		urlName = WebUtility.normalizeUrlName(urlName).orElse("");

		if (urlNameContainsIllegalCharacters) {
			result.setAvailable(false);
			result.setRecommendation(recommendedUrlNameForUrlName(urlName, institutionId, pageId));
		} else if (!urlNameExistsForInstitutionId(urlName, institutionId, pageId)) {
			result.setAvailable(true);
			result.setRecommendation(urlName);
		} else {
			result.setAvailable(false);
			result.setRecommendation(recommendedUrlNameForUrlName(urlName, institutionId, pageId));
		}

		return result;
	}

	@Nonnull
	protected Boolean nameExistsForInstitutionId(@Nonnull String name,
																							 @Nonnull InstitutionId institutionId,
																							 @Nullable UUID pageId) {
		requireNonNull(name);
		requireNonNull(institutionId);

		List<Object> parameters = new ArrayList<>();
		StringBuilder query = new StringBuilder("""
				SELECT COUNT(*) > 0
				FROM v_page p
				WHERE p.institution_id = ?
				AND LOWER(p.name) = LOWER(?)
				""");

		parameters.add(institutionId);
		parameters.add(name);

		if (pageId != null) {
			query.append(" AND p.page_id != ?");
			parameters.add(pageId);
		}

		return getDatabase().queryForObject(query.toString(), Boolean.class, parameters.toArray()).get();
	}


	@Nonnull
	protected Boolean urlNameExistsForInstitutionId(@Nonnull String urlName,
																									@Nonnull InstitutionId institutionId,
																									@Nullable UUID pageId) {
		requireNonNull(urlName);
		requireNonNull(institutionId);

		urlName = WebUtility.normalizeUrlName(urlName).orElse("");

		List<Object> parameters = new ArrayList<>();
		StringBuilder query = new StringBuilder("""
				SELECT COUNT(*) > 0
				FROM v_page p
				WHERE p.institution_id = ?
				AND LOWER(p.url_name) = LOWER(?)
				""");

		parameters.add(institutionId);
		parameters.add(urlName);

		if (pageId != null) {
			Optional<Page> page = findPageById(pageId, institutionId, true);

			if (page.isPresent()) {
				query.append(" AND p.page_group_id != ?");
				parameters.add(page.get().getPageGroupId());
			}
		}

		return getDatabase().queryForObject(query.toString(), Boolean.class, parameters.toArray()).get();
	}

	@Nonnull
	protected String recommendedUrlNameForUrlName(@Nonnull String urlName,
																								@Nonnull InstitutionId institutionId,
																								@Nullable UUID pageId) {
		requireNonNull(urlName);
		requireNonNull(institutionId);

		String recommendedUrlName = urlName;
		boolean suggestedUrlAvailable = !urlNameExistsForInstitutionId(recommendedUrlName, institutionId, pageId);
		int urlSuffix = 1;

		while (!suggestedUrlAvailable) {
			recommendedUrlName = format("%s-%s", urlName, urlSuffix);
			suggestedUrlAvailable = !urlNameExistsForInstitutionId(recommendedUrlName, institutionId, pageId);
			urlSuffix++;
		}

		return recommendedUrlName;
	}

	@Nonnull
	public UUID updatePageSettings(@Nonnull UpdatePageSettingsRequest request) {
		requireNonNull(request);

		String name = trimToNull(request.getName());
		String urlName = trimToNull(request.getUrlName());
		UUID pageId = request.getPageId();
		InstitutionId institutionId = request.getInstitutionId();
		ValidationException validationException = new ValidationException();

		if (name == null)
			validationException.add(new FieldError("name", getStrings().get("Name is required.")));
		if (institutionId == null)
			validationException.add(new FieldError("institutionId", getStrings().get("Institution Id is required.")));
		if (!hasAccessToPage(pageId, institutionId))
			validationException.add(new FieldError("page", getStrings().get("You do not have permission to update this page.")));
		if (urlName == null)
			validationException.add(new FieldError("urlName", getStrings().get("Friendly URL name is required.")));
		else if (WebUtility.urlNameContainsIllegalCharacters(urlName) || !isValidUrlSubdirectory(urlName))
			validationException.add(new FieldError("urlName", getStrings().get("Not a valid Friendly URL")));
		else if (urlNameExistsForInstitutionId(urlName, institutionId, pageId))
			validationException.add(new FieldError("urlName", getStrings().get("Friendly URL name is already in use.")));

		if (validationException.hasErrors())
			throw validationException;

		String normalizedUrlName = urlName.toLowerCase(Locale.ROOT);
		Supplier<UUID> updateSettings = () -> {
			Page page = getDatabase().queryForObject("""
					SELECT * FROM page
					WHERE page_id = ? AND institution_id = ? AND deleted_flag = FALSE
					FOR UPDATE
					""", Page.class, pageId, institutionId).orElseThrow(() -> new ValidationException(
					new FieldError("page", getStrings().get("You do not have permission to update this page."))));

			getDatabase().execute("""
					UPDATE page SET
					name=?, url_name=?, page_location_id=COALESCE(?, page_location_id)
					WHERE page_id=? AND institution_id = ?
					""", name, normalizedUrlName, request.getPageLocationId(), pageId, institutionId);

			if (page.getPageStatusId() == PageStatusId.LIVE) {
				List<String> changedSettings = new ArrayList<>();
				List<Object> parameters = new ArrayList<>();
				if (!Objects.equals(name, page.getName())) {
					changedSettings.add("name = ?");
					parameters.add(name);
				}
				if (!Objects.equals(normalizedUrlName, page.getUrlName())) {
					changedSettings.add("url_name = ?");
					parameters.add(normalizedUrlName);
				}
				if (request.getPageLocationId() != null && request.getPageLocationId() != page.getPageLocationId()) {
					changedSettings.add("page_location_id = ?");
					parameters.add(request.getPageLocationId());
				}

				// Keep saved builder content and copy-only settings while carrying live settings changes forward.
				if (!changedSettings.isEmpty()) {
					parameters.add(pageId);
					parameters.add(institutionId);
					parameters.add(PageStatusId.COPY_FOR_EDITING);
					getDatabase().execute("UPDATE page SET " + String.join(", ", changedSettings) + """
							 WHERE parent_page_id = ? AND institution_id = ?
							 AND page_status_id = ? AND deleted_flag = FALSE
							""", parameters.toArray());
				}
			}

			return pageId;
		};

		return getDatabase().currentTransaction().isPresent()
				? updateSettings.get()
				: getDatabase().transaction(updateSettings::get);
	}

	@Nonnull
	public Optional<PageSection> findPageSectionById(@Nullable UUID pageSectionId,
																									 @Nonnull InstitutionId institutionId) {
		requireNonNull(pageSectionId);
		requireNonNull(institutionId);

		return getDatabase().queryForObject("""
				SELECT *
				FROM v_page_section
				WHERE page_section_id = ?
				AND institution_id = ?
				""", PageSection.class, pageSectionId, institutionId);
	}

	@Nonnull
	public List<PageSection> findPageSectionsByPageId(@Nonnull UUID pageId,
																										@Nonnull InstitutionId institutionId) {
		requireNonNull(pageId);
		requireNonNull(institutionId);

		return getDatabase().queryForList("""
				SELECT *
				FROM v_page_section
				WHERE page_id = ?
				AND institution_id=?
				ORDER BY display_order ASC
				""", PageSection.class, pageId, institutionId);
	}

	@Nonnull
	public UUID createPageSection(@Nonnull CreatePageSectionRequest request) {
		requireNonNull(request);

		UUID pageId = request.getPageId();
		String name = trimToNull(request.getName());
		String headline = trimToNull(request.getHeadline());
		String description = trimToNull(request.getDescription());
		BackgroundColorId backgroundColorId = request.getBackgroundColorId();
		UUID pageSectionId = UUID.randomUUID();
		UUID createdByAccountId = request.getCreatedByAccountId();
		InstitutionId institutionId = request.getInstitutionId();

		ValidationException validationException = new ValidationException();

		if (pageId == null)
			validationException.add(new FieldError("pageId", getStrings().get("Page is required.")));
		if (backgroundColorId == null)
			validationException.add(new FieldError("backgroundColorId", getStrings().get("Background Color is required.")));
		if (institutionId == null)
			validationException.add(new FieldError("institutionId", getStrings().get("Institution ID is required.")));
		if (name == null)
			validationException.add(new FieldError("name", getStrings().get("Name is required.")));
		if (!hasAccessToPage(pageId, institutionId))
			validationException.add(new FieldError("page", getStrings().get("You do not have permission to add a section to this page.")));

		if (validationException.hasErrors())
			throw validationException;

		Integer displayOrder = getDatabase().queryForObject("""
				SELECT COALESCE(MAX(display_order) + 1, 0)
				FROM v_page_section
				WHERE page_id = ?
				""", Integer.class, pageId).get();

		getDatabase().execute("""
				INSERT INTO page_section
				  (page_section_id, page_id, name, headline, description, background_color_id, created_by_account_id, display_order)
				VALUES
				  (?,?,?,?,?,?,?,?)
				""", pageSectionId, pageId, name, headline, description, backgroundColorId, createdByAccountId, displayOrder);

		return pageSectionId;
	}

	@Nonnull
	public void updatePageSectionDisplayOrder(@Nonnull UpdatePageSectionDisplayOrderRequest request) {
		requireNonNull(request);

		if (request.getPageId() == null || request.getInstitutionId() == null || request.getPageSectionIds() == null
				|| !hasAccessToPage(request.getPageId(), request.getInstitutionId()))
			throw new com.soklet.web.exception.AuthorizationException();

		Set<UUID> allowedIds = findPageSectionsByPageId(request.getPageId(), request.getInstitutionId()).stream()
				.map(PageSection::getPageSectionId).collect(Collectors.toSet());

		if (new HashSet<>(request.getPageSectionIds()).size() != request.getPageSectionIds().size()
				|| !allowedIds.containsAll(request.getPageSectionIds()))
			throw new com.soklet.web.exception.AuthorizationException();

		int displayOrder = 0;

		for (UUID pageSectionId : request.getPageSectionIds()) {
			getDatabase().execute("""
					UPDATE page_section
					SET display_order = ?
					WHERE page_section_id = ? AND page_id = ?
					""", displayOrder, pageSectionId, request.getPageId());
			displayOrder++;
		}
	}

	@Nonnull
	public void updatePageRowDisplayOrder(@Nonnull UpdatePageRowDisplayOrderRequest request) {
		requireNonNull(request);

		if (request.getPageSectionId() == null || request.getInstitutionId() == null || request.getPageRowIds() == null
				|| findPageSectionById(request.getPageSectionId(), request.getInstitutionId()).isEmpty())
			throw new com.soklet.web.exception.AuthorizationException();

		Set<UUID> allowedIds = findPageRowsBySectionId(request.getPageSectionId(), request.getInstitutionId()).stream()
				.map(PageRow::getPageRowId).collect(Collectors.toSet());

		if (new HashSet<>(request.getPageRowIds()).size() != request.getPageRowIds().size()
				|| !allowedIds.containsAll(request.getPageRowIds()))
			throw new com.soklet.web.exception.AuthorizationException();

		int displayOrder = 0;

		for (UUID pageRowId : request.getPageRowIds()) {
			getDatabase().execute("""
					UPDATE page_row
					SET display_order = ?
					WHERE page_row_id = ? AND page_section_id = ?
					""", displayOrder, pageRowId, request.getPageSectionId());
			displayOrder++;
		}
	}

	@Nonnull
	public UUID updatePageSection(@Nonnull UpdatePageSectionRequest request) {
		requireNonNull(request);

		UUID pageSectionId = request.getPageSectionId();
		String name = trimToNull(request.getName());
		String headline = trimToNull(request.getHeadline());
		String description = trimToNull(request.getDescription());
		BackgroundColorId backgroundColorId = request.getBackgroundColorId();
		InstitutionId institutionId = request.getInstitutionId();

		ValidationException validationException = new ValidationException();

		Optional<PageSection> pageSection = findPageSectionById(pageSectionId, institutionId);

		if (!pageSection.isPresent())
			validationException.add(new FieldError("pageSection", getStrings().get("Could not find page section.")));
		else if (!hasAccessToPage(pageSection.get().getPageId(), institutionId))
			validationException.add(new FieldError("pageSection", getStrings().get("You do not have permission to update this page section.")));
		if (backgroundColorId == null)
			validationException.add(new FieldError("backgroundColorId", getStrings().get("Background Color is required.")));
		if (name == null)
			validationException.add(new FieldError("name", getStrings().get("Name is required.")));

		if (validationException.hasErrors())
			throw validationException;

		getDatabase().execute("""
				UPDATE page_section SET
				  name=?, headline=?, description=?, background_color_id=?
				WHERE page_section_id=?
				""", name, headline, description, backgroundColorId, pageSectionId);

		return pageSectionId;
	}

	@Nonnull
	public void deletePageSection(@Nonnull UUID pageSectionId,
																@Nonnull InstitutionId institutionId) {
		requireNonNull(pageSectionId);
		requireNonNull(institutionId);

		ValidationException validationException = new ValidationException();
		Optional<PageSection> pageSection = findPageSectionById(pageSectionId, institutionId);

		if (!pageSection.isPresent())
			validationException.add(new FieldError("pageSection", getStrings().get("Could not find page section.")));
		else if (!hasAccessToPage(pageSection.get().getPageId(), institutionId))
			validationException.add(new FieldError("page", getStrings().get("You do not have permission to delete a section from this page.")));
		if (validationException.hasErrors())
			throw validationException;

		UUID pageId = pageSection.get().getPageId();

		getDatabase().execute(""" 
				DELETE FROM page_row_column
				WHERE page_row_id IN
				(SELECT pr.page_row_id
				FROM page_row pr
				WHERE pr.page_section_id =?)
				""", pageSectionId);

		getDatabase().execute("""
				DELETE FROM page_row_group_session
				WHERE page_row_id IN
				(SELECT pr.page_row_id
				FROM page_row pr
				WHERE pr.page_section_id =?)
				""", pageSectionId);

		getDatabase().execute("""
				DELETE FROM page_row_content
				WHERE page_row_id IN
				(SELECT pr.page_row_id
				FROM page_row pr
				WHERE pr.page_section_id =?)
				""", pageSectionId);

		getDatabase().execute("""
				DELETE FROM page_row_tag_group
				WHERE page_row_id IN
				(SELECT pr.page_row_id
				FROM page_row pr
				WHERE pr.page_section_id =?)
				""", pageSectionId);

		getDatabase().execute("""
				DELETE FROM page_row_tag
				WHERE page_row_id IN
				(SELECT pr.page_row_id
				FROM page_row pr
				WHERE pr.page_section_id =?)
				""", pageSectionId);

		getDatabase().execute("""
				DELETE FROM page_row_mailing_list
				WHERE page_row_id IN
				(SELECT pr.page_row_id
				FROM page_row pr
				WHERE pr.page_section_id =?)
				""", pageSectionId);

		getDatabase().execute("""
				DELETE FROM page_row_call_to_action
				WHERE page_row_id IN
				(SELECT pr.page_row_id
				FROM page_row pr
				WHERE pr.page_section_id =?)
				""", pageSectionId);

		getDatabase().execute("""
				DELETE FROM page_row
				WHERE page_section_id=?
				""", pageSectionId);

		getDatabase().execute("""
				DELETE FROM page_section
				WHERE page_section_id = ?
				""", pageSectionId);

		getDatabase().execute("""
				WITH ordered AS (
				  SELECT
				    page_section_id,
				    row_number() OVER (PARTITION BY page_id ORDER BY display_order) - 1 AS new_order
				  FROM page_section
				  WHERE page_id=?
				)
				UPDATE page_section AS ps
				SET display_order = ordered.new_order
				FROM ordered
				WHERE ps.page_section_id = ordered.page_section_id
				AND page_id=?;
				""", pageId, pageId);
	}

	@Nonnull
	public Optional<PageRow> findPageRowById(@Nonnull UUID pageRowId,
																					 @Nonnull InstitutionId institutionId) {
		requireNonNull(pageRowId);
		requireNonNull(institutionId);

		return getDatabase().queryForObject("""
				SELECT *
				FROM v_page_row
				WHERE page_row_id = ?
				AND institution_id = ?
				""", PageRow.class, pageRowId, institutionId);
	}

	@Nonnull
	public void deletePage(@Nullable UUID pageId,
												 @Nullable InstitutionId institutionId) {
		requireNonNull(pageId);
		requireNonNull(institutionId);

		getDatabase().execute("""
				UPDATE page
				SET deleted_flag = TRUE
				WHERE page_id = ?
				AND institution_id = ?
				""", pageId, institutionId);
	}

	@Nonnull
	public List<PageRow> findPageRowsBySectionId(@Nonnull UUID pageSectionId,
																							 @Nonnull InstitutionId institutionId) {
		requireNonNull(pageSectionId);
		requireNonNull(institutionId);

		return getDatabase().queryForList("""
				SELECT *
				FROM v_page_row
				WHERE page_section_id = ?
				AND institution_id = ?
				ORDER BY display_order ASC
				""", PageRow.class, pageSectionId, institutionId);
	}

	@Nonnull
	public UUID createPageRow(@Nonnull CreatePageRowRequest request,
														@Nonnull InstitutionId institutionId) {
		requireNonNull(request);
		requireNonNull(institutionId);

		UUID pageSectionId = request.getPageSectionId();
		UUID pageRowId = UUID.randomUUID();
		UUID pageRowAnchorId = pageRowId;
		RowTypeId rowTypeId = request.getRowTypeId();
		String name = trimToNull(request.getName());
		BackgroundColorId backgroundColorId = request.getBackgroundColorId();
		PageRowPaddingId paddingId = request.getPaddingId();
		PageRowPaddingId paddingTopId = request.getPaddingTopId();
		PageRowPaddingId paddingBottomId = request.getPaddingBottomId();
		UUID createdByAccountId = request.getCreatedByAccountId();
		Integer displayOrder = request.getDisplayOrder();
		ValidationException validationException = new ValidationException();
		Optional<PageSection> pageSection = Optional.empty();

		if (pageSectionId == null)
			validationException.add(new FieldError("pageId", getStrings().get("Page is required.")));
		else {
			pageSection = findPageSectionById(pageSectionId, institutionId);
			if (!pageSection.isPresent())
				validationException.add(new FieldError("pageSection", getStrings().get("Could not find page section.")));
		}
		if (rowTypeId == null)
			validationException.add(new FieldError("rowTypeId", getStrings().get("Row Type is require.")));
		if (pageSectionId != null && !pageSection.isPresent())
			validationException.add(new FieldError("pageSection", getStrings().get("Could not find Page Section")));

		if (validationException.hasErrors())
			throw validationException;

		if (name == null)
			name = defaultRowNameForRowType(rowTypeId);

		if (backgroundColorId == null)
			backgroundColorId = BackgroundColorId.WHITE;
		if (paddingTopId == null)
			paddingTopId = paddingId;
		if (paddingBottomId == null)
			paddingBottomId = paddingId;
		if (paddingTopId == null)
			paddingTopId = PageRowPaddingId.MEDIUM;
		if (paddingBottomId == null)
			paddingBottomId = PageRowPaddingId.MEDIUM;

		if (displayOrder == null)
			displayOrder = getDatabase().queryForObject("""
					SELECT COALESCE(MAX(display_order) + 1, 0)
					FROM v_page_row
					WHERE page_section_id = ?
					""", Integer.class, pageSectionId).get();

		getDatabase().execute("""
				INSERT INTO page_row
				  (page_row_id, page_row_anchor_id, page_section_id, row_type_id, name, background_color_id, padding_id, padding_top_id, padding_bottom_id, created_by_account_id, display_order)
				VALUES
				  (?,?,?,?,?,?,?,?,?,?,?)
				""", pageRowId, pageRowAnchorId, pageSectionId, rowTypeId, name, backgroundColorId, paddingTopId, paddingTopId, paddingBottomId, createdByAccountId, displayOrder);

		return pageRowId;
	}

	@Nonnull
	public UUID duplicatePageRow(@Nonnull UUID pageRowId,
												 @Nonnull UUID createdByAccountId,
												 @Nonnull InstitutionId institutionId) {
		requireNonNull(pageRowId);
		requireNonNull(createdByAccountId);
		requireNonNull(institutionId);

		Optional<PageRow> sourcePageRow = findPageRowById(pageRowId, institutionId);
		ValidationException validationException = new ValidationException();

		if (sourcePageRow.isEmpty())
			validationException.add(new FieldError("pageRowId", getStrings().get("Could not find page row.")));
		else if (sourcePageRow.get().getRowTypeId().equals(RowTypeId.MAILING_LIST))
			validationException.add(new FieldError("rowTypeId", getStrings().get("Subscribe rows cannot be duplicated.")));

		if (validationException.hasErrors())
			throw validationException;

		UUID pageSectionId = sourcePageRow.get().getPageSectionId();

		getDatabase().queryForObject("""
				SELECT page_section_id
				FROM page_section
				WHERE page_section_id = ?
				FOR UPDATE
				""", UUID.class, pageSectionId).orElseThrow();

		List<PageRow> lockedPageRows = getDatabase().queryForList("""
				SELECT *
				FROM page_row
				WHERE page_section_id = ?
				AND deleted_flag = FALSE
				ORDER BY display_order
				FOR UPDATE
				""", PageRow.class, pageSectionId);
		PageRow lockedSource = lockedPageRows.stream()
				.filter(pageRow -> pageRowId.equals(pageRow.getPageRowId()))
				.findFirst()
				.orElseThrow();
		Integer duplicateDisplayOrder = lockedSource.getDisplayOrder() + 1;
		UUID duplicatedPageRowId = UUID.randomUUID();
		String sourceName = lockedSource.getName() == null
				? defaultRowNameForRowType(lockedSource.getRowTypeId())
				: lockedSource.getName();

		getDatabase().execute("""
				UPDATE page_row
				SET display_order = display_order + 1
				WHERE page_section_id = ?
				AND deleted_flag = FALSE
				AND display_order >= ?
				""", pageSectionId, duplicateDisplayOrder);

		copyPageRowRecords(pageRowId, duplicatedPageRowId, duplicatedPageRowId, pageSectionId,
				format("%s Copy", sourceName), duplicateDisplayOrder, createdByAccountId);

		return duplicatedPageRowId;
	}

	@Nonnull
	public void deletePageRow(@Nonnull UUID pageRowId,
														@Nonnull InstitutionId institutionId) {
		requireNonNull(pageRowId);

		ValidationException validationException = new ValidationException();
		Optional<PageRow> pageRow = findPageRowById(pageRowId, institutionId);
		UUID pageSectionId = null;

		if (!pageRow.isPresent())
			validationException.add(new FieldError("pageRow", getStrings().get("Could not find page row.")));
		else {
			pageSectionId = pageRow.get().getPageSectionId();
			Optional<PageSection> pageSection = findPageSectionById(pageSectionId, institutionId);
			if (!hasAccessToPage(pageSection.get().getPageId(), institutionId))
				validationException.add(new FieldError("pageRow", getStrings().get("You do not have permission to delete this row.")));
		}

		if (validationException.hasErrors())
			throw validationException;

		getDatabase().execute("""
				DELETE FROM page_row_column
				WHERE page_row_id =?
				""", pageRowId);

		getDatabase().execute("""
				DELETE FROM page_row_group_session
				WHERE page_row_id =?
				""", pageRowId);

		getDatabase().execute("""
				DELETE FROM page_row_content
				WHERE page_row_id =?
				""", pageRowId);

		getDatabase().execute("""
				DELETE FROM page_row_tag_group
				WHERE page_row_id =?
				""", pageRowId);

		getDatabase().execute("""
				DELETE FROM page_row_tag
				WHERE page_row_id =?
				""", pageRowId);

		getDatabase().execute("""
				DELETE FROM page_row_mailing_list
				WHERE page_row_id =?
				""", pageRowId);

		getDatabase().execute("""
				DELETE FROM page_row_call_to_action
				WHERE page_row_id =?
				""", pageRowId);

		getDatabase().execute("""
				DELETE FROM page_row
				WHERE page_row_id =?
				""", pageRowId);

		getDatabase().execute("""
				WITH ordered AS (
				  SELECT
				    page_row_id,
				    row_number() OVER (PARTITION BY page_section_id ORDER BY display_order) - 1 AS new_order
				  FROM page_row
				  WHERE page_section_id=?
				)
				UPDATE page_row AS pr
				SET display_order = ordered.new_order
				FROM ordered
				WHERE pr.page_row_id = ordered.page_row_id
				AND page_section_id=?;
				""", pageSectionId, pageSectionId);
	}

	@Nonnull
	public UUID updatePageRow(@Nonnull UpdatePageRowRequest request,
														@Nonnull InstitutionId institutionId) {
		requireNonNull(request);
		requireNonNull(institutionId);

		UUID pageRowId = request.getPageRowId();
		String name = trimToNull(request.getName());
		BackgroundColorId backgroundColorId = request.getBackgroundColorId();
		PageRowPaddingId paddingId = request.getPaddingId();
		PageRowPaddingId paddingTopId = request.getPaddingTopId();
		PageRowPaddingId paddingBottomId = request.getPaddingBottomId();
		ValidationException validationException = new ValidationException();

		Optional<PageRow> pageRow = findPageRowById(pageRowId, institutionId);

		if (paddingTopId == null)
			paddingTopId = paddingId;
		if (paddingBottomId == null)
			paddingBottomId = paddingId;

		if (!pageRow.isPresent())
			validationException.add(new FieldError("pageRow", getStrings().get("Could not find page row.")));
		if (name == null)
			validationException.add(new FieldError("name", getStrings().get("Name is required.")));
		if (backgroundColorId == null)
			validationException.add(new FieldError("backgroundColorId", getStrings().get("Background Color is required.")));
		if (paddingTopId == null)
			validationException.add(new FieldError("paddingTopId", getStrings().get("Top padding is required.")));
		if (paddingBottomId == null)
			validationException.add(new FieldError("paddingBottomId", getStrings().get("Bottom padding is required.")));

		if (validationException.hasErrors())
			throw validationException;

		getDatabase().execute("""
				UPDATE page_row SET
				  name=?, background_color_id=?, padding_id=?, padding_top_id=?, padding_bottom_id=?
				WHERE page_row_id=?
				""", name, backgroundColorId, paddingTopId, paddingTopId, paddingBottomId, pageRowId);

		return pageRowId;
	}

	@Nonnull
	public Optional<PageRowColumn> findPageRowColumnByPageRowIdAndDisplayOrder(@Nullable UUID pageRowId,
																																						 @Nullable Integer displayOrder) {
		requireNonNull(pageRowId);
		requireNonNull(displayOrder);

		return getDatabase().queryForObject("""
				SELECT *
				FROM v_page_row_column
				WHERE page_row_id = ?
				AND column_display_order = ?
				""", PageRowColumn.class, pageRowId, displayOrder);
	}

	@Nonnull
	public Optional<PageRowColumn> findPageRowColumnById(@Nullable UUID pageRowColumnId) {
		requireNonNull(pageRowColumnId);

		return getDatabase().queryForObject("""
				SELECT *
				FROM v_page_row_column
				WHERE page_row_column_id = ?
				""", PageRowColumn.class, pageRowColumnId);
	}

	@Nonnull
	public List<PageRowColumn> findPageRowColumnsByPageRowId(@Nullable UUID pageRowId) {
		requireNonNull(pageRowId);

		return getDatabase().queryForList("""
				SELECT *
				FROM v_page_row_column
				WHERE page_row_id = ?
				ORDER BY column_display_order ASC
				""", PageRowColumn.class, pageRowId);
	}

	@Nonnull
	public UUID createPageRowOneColumn(@Nonnull CreatePageRowCustomOneColumnRequest request,
																		 @Nonnull InstitutionId institutionId) {
		return createPageRowOneColumn(request, institutionId, RowTypeId.ONE_COLUMN_IMAGE);
	}

	@Nonnull
	public UUID createPageRowOneColumn(@Nonnull CreatePageRowCustomOneColumnRequest request,
																		 @Nonnull InstitutionId institutionId,
																		 @Nonnull RowTypeId rowTypeId) {
		requireNonNull(request);
		requireNonNull(institutionId);
		requireNonNull(rowTypeId);

		UUID pageSectionId = request.getPageSectionId();
		UUID createdByAccountId = request.getCreatedByAccountId();

		ValidationException validationException = new ValidationException();

		if (pageSectionId == null)
			validationException.add(new FieldError("pageRowId", getStrings().get("Page row is required.")));

		if (validationException.hasErrors())
			throw validationException;

		Integer displayOrder = findNextRowDisplayOrderByPageSectionId(pageSectionId);

		CreatePageRowRequest createPageRowRequest = new CreatePageRowRequest();
		createPageRowRequest.setPageSectionId(pageSectionId);
		createPageRowRequest.setCreatedByAccountId(createdByAccountId);
		createPageRowRequest.setDisplayOrder(displayOrder);
		createPageRowRequest.setRowTypeId(rowTypeId);

		UUID pageRowId = createPageRow(createPageRowRequest, institutionId);

		request.getColumnOne().setColumnDisplayOrder(0);
		createPageRowColumn(request.getColumnOne(), pageRowId);

		return pageRowId;
	}

	@Nonnull
	public UUID updatePageRowOneColumn(@Nonnull UpdatePageRowCustomOneColumnRequest request,
																		 @Nonnull InstitutionId institutionId) {
		requireNonNull(request);

		UUID pageRowId = request.getPageRowId();
		CreatePageRowColumnRequest columnOne = request.getColumnOne();
		Optional<PageRow> pageRow = findPageRowById(pageRowId, institutionId);

		ValidationException validationException = new ValidationException();

		if (!pageRow.isPresent())
			validationException.add(new FieldError("pageRowId", getStrings().get("Page is required.")));
		if (pageRow.isPresent() && !isOneColumnRowType(pageRow.get().getRowTypeId()))
			validationException.add(new FieldError("rowTypeId", getStrings()
					.get(format("Row provided is of type %s, a one-column row type is required.", pageRow.get().getRowTypeId()))));
		if (columnOne == null)
			validationException.add(new FieldError("columnOne", getStrings().get("Column one is required.")));

		if (validationException.hasErrors())
			throw validationException;

		UpdatePageRowColumnRequest updatePageRowColumnRequest = new UpdatePageRowColumnRequest();
		updatePageRowColumnRequest.setColumnDisplayOrder(0);
		updatePageRowColumnRequest.setDescription(request.getColumnOne().getDescription());
		updatePageRowColumnRequest.setHeadline(request.getColumnOne().getHeadline());
		updatePageRowColumnRequest.setImageFileUploadId(request.getColumnOne().getImageFileUploadId());
		updatePageRowColumnRequest.setImageAltText(request.getColumnOne().getImageAltText());
		updatePageRowColumnRequest.setPageRowId(pageRowId);

		updatePageRowColumn(updatePageRowColumnRequest);

		return pageRowId;
	}

	@Nonnull
	public UUID updatePageRowTwoColumn(@Nonnull UpdatePageRowCustomTwoColumnRequest request,
																		 @Nonnull InstitutionId institutionId) {
		requireNonNull(request);

		UUID pageRowId = request.getPageRowId();
		CreatePageRowColumnRequest columnOne = request.getColumnOne();
		Optional<PageRow> pageRow = findPageRowById(pageRowId, institutionId);

		ValidationException validationException = new ValidationException();

		if (!pageRow.isPresent())
			validationException.add(new FieldError("pageRowId", getStrings().get("Page is required.")));
		if (pageRow.isPresent() && !isTwoColumnRowType(pageRow.get().getRowTypeId()))
			validationException.add(new FieldError("rowTypeId", getStrings()
					.get(format("Row provided is of type %s, a two-column row type is required.", pageRow.get().getRowTypeId()))));
		if (columnOne == null)
			validationException.add(new FieldError("columnOne", getStrings().get("Column one is required.")));

		if (validationException.hasErrors())
			throw validationException;

		UpdatePageRowColumnRequest updatePageRowColumnRequest1 = new UpdatePageRowColumnRequest();
		updatePageRowColumnRequest1.setColumnDisplayOrder(0);
		updatePageRowColumnRequest1.setDescription(request.getColumnOne().getDescription());
		updatePageRowColumnRequest1.setHeadline(request.getColumnOne().getHeadline());
		updatePageRowColumnRequest1.setImageFileUploadId(request.getColumnOne().getImageFileUploadId());
		updatePageRowColumnRequest1.setImageAltText(request.getColumnOne().getImageAltText());
		updatePageRowColumnRequest1.setPageRowId(pageRowId);

		updatePageRowColumn(updatePageRowColumnRequest1);

		UpdatePageRowColumnRequest updatePageRowColumnRequest2 = new UpdatePageRowColumnRequest();
		updatePageRowColumnRequest2.setColumnDisplayOrder(1);
		updatePageRowColumnRequest2.setDescription(request.getColumnTwo().getDescription());
		updatePageRowColumnRequest2.setHeadline(request.getColumnTwo().getHeadline());
		updatePageRowColumnRequest2.setImageFileUploadId(request.getColumnTwo().getImageFileUploadId());
		updatePageRowColumnRequest2.setImageAltText(request.getColumnTwo().getImageAltText());
		updatePageRowColumnRequest2.setPageRowId(pageRowId);

		updatePageRowColumn(updatePageRowColumnRequest2);

		return pageRowId;
	}

	@Nonnull
	public UUID updatePageRowThreeColumn(@Nonnull UpdatePageRowCustomThreeColumnRequest request,
																			 @Nonnull InstitutionId institutionId) {
		requireNonNull(request);

		UUID pageRowId = request.getPageRowId();
		CreatePageRowColumnRequest columnOne = request.getColumnOne();
		Optional<PageRow> pageRow = findPageRowById(pageRowId, institutionId);

		ValidationException validationException = new ValidationException();

		if (!pageRow.isPresent())
			validationException.add(new FieldError("pageRowId", getStrings().get("Page is required.")));
		if (pageRow.isPresent() && !pageRow.get().getRowTypeId().equals(RowTypeId.THREE_COLUMN_IMAGE))
			validationException.add(new FieldError("rowTypeId", getStrings()
					.get(format("Row provided is of type %s, %s is required.", pageRow.get().getRowTypeId(), RowTypeId.THREE_COLUMN_IMAGE))));
		if (columnOne == null)
			validationException.add(new FieldError("columnOne", getStrings().get("Column one is required.")));

		if (validationException.hasErrors())
			throw validationException;

		UpdatePageRowColumnRequest updatePageRowColumnRequest1 = new UpdatePageRowColumnRequest();
		updatePageRowColumnRequest1.setColumnDisplayOrder(0);
		updatePageRowColumnRequest1.setDescription(request.getColumnOne().getDescription());
		updatePageRowColumnRequest1.setHeadline(request.getColumnOne().getHeadline());
		updatePageRowColumnRequest1.setImageFileUploadId(request.getColumnOne().getImageFileUploadId());
		updatePageRowColumnRequest1.setImageAltText(request.getColumnOne().getImageAltText());
		updatePageRowColumnRequest1.setPageRowId(pageRowId);

		updatePageRowColumn(updatePageRowColumnRequest1);

		UpdatePageRowColumnRequest updatePageRowColumnRequest2 = new UpdatePageRowColumnRequest();
		updatePageRowColumnRequest2.setColumnDisplayOrder(1);
		updatePageRowColumnRequest2.setDescription(request.getColumnTwo().getDescription());
		updatePageRowColumnRequest2.setHeadline(request.getColumnTwo().getHeadline());
		updatePageRowColumnRequest2.setImageFileUploadId(request.getColumnTwo().getImageFileUploadId());
		updatePageRowColumnRequest2.setImageAltText(request.getColumnTwo().getImageAltText());
		updatePageRowColumnRequest2.setPageRowId(pageRowId);

		updatePageRowColumn(updatePageRowColumnRequest2);

		UpdatePageRowColumnRequest updatePageRowColumnRequest3 = new UpdatePageRowColumnRequest();
		updatePageRowColumnRequest3.setColumnDisplayOrder(2);
		updatePageRowColumnRequest3.setDescription(request.getColumnThree().getDescription());
		updatePageRowColumnRequest3.setHeadline(request.getColumnThree().getHeadline());
		updatePageRowColumnRequest3.setImageFileUploadId(request.getColumnThree().getImageFileUploadId());
		updatePageRowColumnRequest3.setImageAltText(request.getColumnThree().getImageAltText());
		updatePageRowColumnRequest3.setPageRowId(pageRowId);

		updatePageRowColumn(updatePageRowColumnRequest3);

		return pageRowId;
	}

	@Nonnull
	public UUID createPageRowTwoColumn(@Nonnull CreatePageRowCustomTwoColumnRequest request,
																		 @Nonnull InstitutionId institutionId) {
		return createPageRowTwoColumn(request, institutionId, RowTypeId.TWO_COLUMN_IMAGE);
	}

	@Nonnull
	public UUID createPageRowTwoColumn(@Nonnull CreatePageRowCustomTwoColumnRequest request,
																		 @Nonnull InstitutionId institutionId,
																		 @Nonnull RowTypeId rowTypeId) {
		requireNonNull(request);
		requireNonNull(institutionId);
		requireNonNull(rowTypeId);

		UUID pageSectionId = request.getPageSectionId();
		UUID createdByAccountId = request.getCreatedByAccountId();

		ValidationException validationException = new ValidationException();

		if (pageSectionId == null)
			validationException.add(new FieldError("pageRowId", getStrings().get("Page row is required.")));

		if (validationException.hasErrors())
			throw validationException;

		Integer displayOrder = findNextRowDisplayOrderByPageSectionId(pageSectionId);

		CreatePageRowRequest createPageRowRequest = new CreatePageRowRequest();
		createPageRowRequest.setPageSectionId(pageSectionId);
		createPageRowRequest.setCreatedByAccountId(createdByAccountId);
		createPageRowRequest.setDisplayOrder(displayOrder);
		createPageRowRequest.setRowTypeId(rowTypeId);

		UUID pageRowId = createPageRow(createPageRowRequest, institutionId);

		request.getColumnOne().setColumnDisplayOrder(0);
		request.getColumnTwo().setColumnDisplayOrder(1);
		createPageRowColumn(request.getColumnOne(), pageRowId);
		createPageRowColumn(request.getColumnTwo(), pageRowId);

		return pageRowId;
	}

	@Nonnull
	public UUID createPageRowThreeColumn(@Nonnull CreatePageRowCustomThreeColumnRequest request,
																			 @Nonnull InstitutionId institutionId) {
		requireNonNull(request);

		UUID pageSectionId = request.getPageSectionId();
		UUID createdByAccountId = request.getCreatedByAccountId();

		ValidationException validationException = new ValidationException();

		if (pageSectionId == null)
			validationException.add(new FieldError("pageRowId", getStrings().get("Page row is required.")));

		if (validationException.hasErrors())
			throw validationException;

		Integer displayOrder = findNextRowDisplayOrderByPageSectionId(pageSectionId);

		CreatePageRowRequest createPageRowRequest = new CreatePageRowRequest();
		createPageRowRequest.setPageSectionId(pageSectionId);
		createPageRowRequest.setCreatedByAccountId(createdByAccountId);
		createPageRowRequest.setDisplayOrder(displayOrder);
		createPageRowRequest.setRowTypeId(RowTypeId.THREE_COLUMN_IMAGE);

		UUID pageRowId = createPageRow(createPageRowRequest, institutionId);

		request.getColumnOne().setColumnDisplayOrder(0);
		request.getColumnTwo().setColumnDisplayOrder(1);
		request.getColumnThree().setColumnDisplayOrder(2);
		createPageRowColumn(request.getColumnOne(), pageRowId);
		createPageRowColumn(request.getColumnTwo(), pageRowId);
		createPageRowColumn(request.getColumnThree(), pageRowId);

		return pageRowId;
	}

	@Nonnull
	public UUID createPageRowColumn(@Nonnull CreatePageRowColumnRequest request,
																	@Nonnull UUID pageRowId) {
		requireNonNull(request);
		requireNonNull(pageRowId);

		UUID pageRowColumnId = UUID.randomUUID();
		String headline = trimToNull(request.getHeadline());
		String description = trimToNull(request.getDescription());
		String imageFileUploadIdString = request.getImageFileUploadId();
		String imageAltText = trimToNull(request.getImageAltText());
		Boolean usePlaceholderImage = request.getUsePlaceholderImage() == null ? false : request.getUsePlaceholderImage();
		Integer columnDisplayOrder = request.getColumnDisplayOrder();
		PageRowColumnContentOrderId contentOrderId = request.getContentOrderId() == null ? PageRowColumnContentOrderId.IMAGE_THEN_TEXT : request.getContentOrderId();
		UUID imageFileUploadId = null;

		if (isValidUUID(imageFileUploadIdString))
			imageFileUploadId = UUID.fromString(imageFileUploadIdString);

		ValidationException validationException = new ValidationException();

		if (pageRowId == null)
			validationException.add(new FieldError("pageRowId", getStrings().get("Page row is required.")));
		if (columnDisplayOrder == null)
			validationException.add(new FieldError("columnDisplayOrder", getStrings().get("Column display order is required.")));

		if (validationException.hasErrors())
			throw validationException;

		getDatabase().execute("""
				INSERT INTO page_row_column
				  (page_row_column_id, page_row_id, headline, description, image_file_upload_id, image_alt_text, use_placeholder_image, column_display_order, content_order_id)
				VALUES
				  (?,?,?,?,?,?,?,?,?)
				""", pageRowColumnId, pageRowId, headline, description, imageFileUploadId, imageAltText, usePlaceholderImage, columnDisplayOrder, contentOrderId.name());

		return pageRowColumnId;
	}

	@Nonnull
	public UUID createCustomPageRowColumn(@Nonnull CreatePageRowColumnRequest request,
																				@Nonnull UUID pageRowId,
																				@Nonnull InstitutionId institutionId) {
		requireNonNull(request);
		requireNonNull(pageRowId);
		requireNonNull(institutionId);

		return withLockedPageRow(pageRowId, () -> {
			ValidationException validationException = new ValidationException();
			Optional<PageRow> pageRow = findPageRowById(pageRowId, institutionId);

			if (!pageRow.isPresent())
				validationException.add(new FieldError("pageRow", getStrings().get("Could not find page row.")));
			else if (!pageRow.get().getRowTypeId().equals(RowTypeId.CUSTOM_ROW))
				validationException.add(new FieldError("rowTypeId", getStrings()
						.get(format("Row provided is of type %s, %s is required.", pageRow.get().getRowTypeId(), RowTypeId.CUSTOM_ROW))));

			List<PageRowColumn> pageRowColumns = pageRow.isPresent() ? findPageRowColumnsByPageRowId(pageRowId) : List.of();

			if (pageRowColumns.size() >= 4)
				validationException.add(new FieldError("pageRowColumn", getStrings().get("Custom rows can have at most 4 columns.")));

			if (validationException.hasErrors())
				throw validationException;

			rewritePageRowColumnDisplayOrder(pageRowId, pageRowColumns.stream()
					.map(PageRowColumn::getPageRowColumnId)
					.collect(Collectors.toList()));
			request.setColumnDisplayOrder(pageRowColumns.size());

			return createPageRowColumn(request, pageRowId);
		});
	}

	public void updatePageRowColumn(@Nonnull UpdatePageRowColumnRequest request) {
		requireNonNull(request);

		UUID pageRowId = request.getPageRowId();
		String headline = trimToNull(request.getHeadline());
		String description = trimToNull(request.getDescription());
		String imageAltText = trimToNull(request.getImageAltText());
		Boolean usePlaceholderImage = request.getUsePlaceholderImage();
		Integer columnDisplayOrder = request.getColumnDisplayOrder();
		PageRowColumnContentOrderId contentOrderId = request.getContentOrderId();
		String imageFileUploadIdString = request.getImageFileUploadId();
		UUID imageFileUploadId = null;

		if (isValidUUID(imageFileUploadIdString))
			imageFileUploadId = UUID.fromString(imageFileUploadIdString);

		ValidationException validationException = new ValidationException();

		if (pageRowId == null)
			validationException.add(new FieldError("pageRowId", getStrings().get("Page row is required.")));
		if (columnDisplayOrder == null)
			validationException.add(new FieldError("columnDisplayOrder", getStrings().get("Display order is required.")));

		if (validationException.hasErrors())
			throw validationException;

		getDatabase().execute("""
				UPDATE page_row_column SET
				headline=?, description=?, image_file_upload_id=?, image_alt_text=?, use_placeholder_image=COALESCE(?, use_placeholder_image), content_order_id=COALESCE(?, content_order_id)
				WHERE page_row_id=? 
				AND column_display_order=?
				""", headline, description, imageFileUploadId, imageAltText, usePlaceholderImage, contentOrderId == null ? null : contentOrderId.name(), pageRowId, columnDisplayOrder);

	}

	public void updateCustomPageRowColumn(@Nonnull UUID pageRowColumnId,
																				@Nonnull UpdatePageRowColumnRequest request,
																				@Nonnull InstitutionId institutionId) {
		requireNonNull(pageRowColumnId);
		requireNonNull(request);
		requireNonNull(institutionId);

		UUID pageRowId = request.getPageRowId();

		if (pageRowId == null)
			throw new ValidationException(new FieldError("pageRowId", getStrings().get("Page row is required.")));

		withLockedPageRow(pageRowId, () -> {
			ValidationException validationException = new ValidationException();
			Optional<PageRow> pageRow = findPageRowById(pageRowId, institutionId);
			Optional<PageRowColumn> pageRowColumn = findPageRowColumnById(pageRowColumnId);

			if (!pageRow.isPresent())
				validationException.add(new FieldError("pageRow", getStrings().get("Could not find page row.")));
			else if (!pageRow.get().getRowTypeId().equals(RowTypeId.CUSTOM_ROW))
				validationException.add(new FieldError("rowTypeId", getStrings()
						.get(format("Row provided is of type %s, %s is required.", pageRow.get().getRowTypeId(), RowTypeId.CUSTOM_ROW))));

			if (!pageRowColumn.isPresent())
				validationException.add(new FieldError("pageRowColumn", getStrings().get("Could not find page row column.")));
			else if (!pageRowColumn.get().getPageRowId().equals(pageRowId))
				validationException.add(new FieldError("pageRowColumn", getStrings().get("Page row column does not belong to page row.")));

			if (validationException.hasErrors())
				throw validationException;

			updatePageRowColumnById(pageRowColumnId, request);
			return null;
		});
	}

	public void deleteCustomPageRowColumn(@Nonnull UUID pageRowId,
																				@Nonnull UUID pageRowColumnId,
																				@Nonnull InstitutionId institutionId) {
		requireNonNull(pageRowId);
		requireNonNull(pageRowColumnId);
		requireNonNull(institutionId);

		withLockedPageRow(pageRowId, () -> {
			ValidationException validationException = new ValidationException();
			Optional<PageRow> pageRow = findPageRowById(pageRowId, institutionId);
			Optional<PageRowColumn> pageRowColumn = findPageRowColumnById(pageRowColumnId);

			if (!pageRow.isPresent())
				validationException.add(new FieldError("pageRow", getStrings().get("Could not find page row.")));
			else if (!pageRow.get().getRowTypeId().equals(RowTypeId.CUSTOM_ROW))
				validationException.add(new FieldError("rowTypeId", getStrings()
						.get(format("Row provided is of type %s, %s is required.", pageRow.get().getRowTypeId(), RowTypeId.CUSTOM_ROW))));

			if (!pageRowColumn.isPresent())
				validationException.add(new FieldError("pageRowColumn", getStrings().get("Could not find page row column.")));
			else if (!pageRowColumn.get().getPageRowId().equals(pageRowId))
				validationException.add(new FieldError("pageRowColumn", getStrings().get("Page row column does not belong to page row.")));

			if (validationException.hasErrors())
				throw validationException;

			getDatabase().execute("""
					DELETE FROM page_row_column
					WHERE page_row_column_id = ?
					AND page_row_id = ?
					""", pageRowColumnId, pageRowId);

			List<UUID> remainingPageRowColumnIds = findPageRowColumnsByPageRowId(pageRowId).stream()
					.map(PageRowColumn::getPageRowColumnId)
					.collect(Collectors.toList());
			rewritePageRowColumnDisplayOrder(pageRowId, remainingPageRowColumnIds);
			return null;
		});
	}

	public void updateCustomPageRowColumnDisplayOrder(@Nonnull UpdatePageRowColumnDisplayOrderRequest request,
																										@Nonnull InstitutionId institutionId) {
		requireNonNull(request);
		requireNonNull(institutionId);

		UUID pageRowId = request.getPageRowId();

		if (pageRowId == null)
			throw new ValidationException(new FieldError("pageRowId", getStrings().get("Page row is required.")));

		withLockedPageRow(pageRowId, () -> {
			List<UUID> pageRowColumnIds = request.getPageRowColumnIds();
			ValidationException validationException = new ValidationException();
			Optional<PageRow> pageRow = findPageRowById(pageRowId, institutionId);

			if (!pageRow.isPresent())
				validationException.add(new FieldError("pageRow", getStrings().get("Could not find page row.")));
			else if (!pageRow.get().getRowTypeId().equals(RowTypeId.CUSTOM_ROW))
				validationException.add(new FieldError("rowTypeId", getStrings()
						.get(format("Row provided is of type %s, %s is required.", pageRow.get().getRowTypeId(), RowTypeId.CUSTOM_ROW))));

			if (pageRowColumnIds == null || pageRowColumnIds.isEmpty())
				validationException.add(new FieldError("pageRowColumnIds", getStrings().get("At least one page row column is required.")));

			List<PageRowColumn> existingPageRowColumns = pageRow.isPresent() ? findPageRowColumnsByPageRowId(pageRowId) : List.of();
			Set<UUID> existingPageRowColumnIds = existingPageRowColumns.stream()
					.map(PageRowColumn::getPageRowColumnId)
					.collect(Collectors.toSet());

			if (pageRowColumnIds != null) {
				if (pageRowColumnIds.stream().anyMatch(Objects::isNull))
					validationException.add(new FieldError("pageRowColumnIds", getStrings().get("Page row columns are required.")));
				if (new HashSet<>(pageRowColumnIds).size() != pageRowColumnIds.size())
					validationException.add(new FieldError("pageRowColumnIds", getStrings().get("Duplicate page row columns were provided.")));
				if (!existingPageRowColumnIds.equals(new HashSet<>(pageRowColumnIds)))
					validationException.add(new FieldError("pageRowColumnIds", getStrings().get("All custom row columns are required for reordering.")));
			}

			if (validationException.hasErrors())
				throw validationException;

			rewritePageRowColumnDisplayOrder(pageRowId, pageRowColumnIds);
			return null;
		});
	}

	private void updatePageRowColumnById(@Nonnull UUID pageRowColumnId,
																			 @Nonnull UpdatePageRowColumnRequest request) {
		requireNonNull(pageRowColumnId);
		requireNonNull(request);

		UUID pageRowId = request.getPageRowId();
		String headline = trimToNull(request.getHeadline());
		String description = trimToNull(request.getDescription());
		String imageAltText = trimToNull(request.getImageAltText());
		Boolean usePlaceholderImage = request.getUsePlaceholderImage();
		PageRowColumnContentOrderId contentOrderId = request.getContentOrderId();
		String imageFileUploadIdString = request.getImageFileUploadId();
		UUID imageFileUploadId = isValidUUID(imageFileUploadIdString) ? UUID.fromString(imageFileUploadIdString) : null;

		getDatabase().execute("""
				UPDATE page_row_column SET
				headline=?, description=?, image_file_upload_id=?, image_alt_text=?, use_placeholder_image=COALESCE(?, use_placeholder_image), content_order_id=COALESCE(?, content_order_id)
				WHERE page_row_column_id=?
				AND page_row_id=?
				""", headline, description, imageFileUploadId, imageAltText, usePlaceholderImage,
				contentOrderId == null ? null : contentOrderId.name(), pageRowColumnId, pageRowId);
	}

	private void rewritePageRowColumnDisplayOrder(@Nonnull UUID pageRowId,
																								 @Nonnull List<UUID> pageRowColumnIds) {
		requireNonNull(pageRowId);
		requireNonNull(pageRowColumnIds);

		// Move every existing order outside the valid nonnegative range first. This keeps each intermediate
		// statement collision-free even when a uniqueness constraint is checked immediately.
		getDatabase().execute("""
				UPDATE page_row_column
				SET column_display_order = -column_display_order - 1
				WHERE page_row_id = ?
				""", pageRowId);

		for (int displayOrder = 0; displayOrder < pageRowColumnIds.size(); displayOrder++) {
			getDatabase().execute("""
					UPDATE page_row_column
					SET column_display_order = ?
					WHERE page_row_column_id = ?
					AND page_row_id = ?
					""", displayOrder, pageRowColumnIds.get(displayOrder), pageRowId);
		}
	}

	private <T> T withLockedPageRow(@Nonnull UUID pageRowId,
											@Nonnull Supplier<T> operation) {
		requireNonNull(pageRowId);
		requireNonNull(operation);

		getDatabase().queryForObject("""
				SELECT page_row_id
				FROM page_row
				WHERE page_row_id = ?
				FOR UPDATE
				""", UUID.class, pageRowId);

		return operation.get();
	}

	@Nonnull
	private String defaultRowNameForRowType(@Nonnull RowTypeId rowTypeId) {
		requireNonNull(rowTypeId);

		if (rowTypeId.equals(RowTypeId.RESOURCES))
			return "Resources";
		if (rowTypeId.equals(RowTypeId.GROUP_SESSIONS))
			return "Group Sessions";
		if (rowTypeId.equals(RowTypeId.TAG_GROUP))
			return "Tag Group";
		if (rowTypeId.equals(RowTypeId.TAG))
			return "Tag";
		if (rowTypeId.equals(RowTypeId.CUSTOM_ROW))
			return "Custom Row";
		if (rowTypeId.equals(RowTypeId.ONE_COLUMN_TEXT) || rowTypeId.equals(RowTypeId.TWO_COLUMN_TEXT))
			return "Text";
		if (rowTypeId.equals(RowTypeId.MAILING_LIST))
			return "Subscribe";
		if (rowTypeId.equals(RowTypeId.CALL_TO_ACTION_BLOCK))
			return "Call-to-Action (Block)";
		if (rowTypeId.equals(RowTypeId.CALL_TO_ACTION_FULL_WIDTH))
			return "Call-to-Action (Full-width)";

		return "Text & Image";
	}

	private boolean isOneColumnRowType(@Nonnull RowTypeId rowTypeId) {
		requireNonNull(rowTypeId);

		return rowTypeId.equals(RowTypeId.ONE_COLUMN_IMAGE)
				|| rowTypeId.equals(RowTypeId.ONE_COLUMN_IMAGE_RIGHT)
				|| rowTypeId.equals(RowTypeId.ONE_COLUMN_TEXT);
	}

	private boolean isTwoColumnRowType(@Nonnull RowTypeId rowTypeId) {
		requireNonNull(rowTypeId);

		return rowTypeId.equals(RowTypeId.TWO_COLUMN_IMAGE)
				|| rowTypeId.equals(RowTypeId.TWO_COLUMN_TEXT);
	}

	@Nonnull
	private Integer findNextRowDisplayOrderByPageSectionId(@Nonnull UUID pageSectionId) {
		return getDatabase().queryForObject("""
				SELECT COALESCE(MAX(display_order) + 1, 0)
				FROM v_page_row
				WHERE page_section_id = ?
				""", Integer.class, pageSectionId).get();
	}

	@Nonnull
	public List<PageRowContent> findPageRowContentByPageRowId(@Nullable UUID pageRowId) {
		requireNonNull(pageRowId);

		return getDatabase().queryForList("""
				SELECT *
				FROM v_page_row_content
				WHERE page_row_id = ?
				ORDER BY content_display_order ASC
				""", PageRowContent.class, pageRowId);
	}

	@Nonnull
	public List<Content> findContentByPageRowId(@Nonnull UUID pageRowId,
																							@Nonnull Boolean includeOnlyLive) {
		requireNonNull(pageRowId);
		requireNonNull(includeOnlyLive);

		List<Object> parameters = new ArrayList<>();
		StringBuilder query = new StringBuilder("""
				SELECT va.*
				FROM v_admin_content va, v_page_row_content vp
				WHERE va.content_id = vp.content_id
				AND vp.page_row_id = ?
				""");
		parameters.add(pageRowId);

		if (includeOnlyLive) {
			query.append(" AND content_status_id = ? ");
			parameters.add(ContentStatusId.LIVE);
		}

		query.append(" ORDER BY vp.content_display_order");

		return getDatabase().queryForList(query.toString(), Content.class, parameters.toArray());
	}

	@Nonnull
	public void updatePageRowContent(@Nonnull UpdatePageRowContentRequest request,
																	 @Nonnull InstitutionId institutionId) {
		requireNonNull(request);

		UUID pageRowId = request.getPageRowId();
		List<UUID> contentIds = request.getContentIds();

		Optional<PageRow> pageRow = findPageRowById(pageRowId, institutionId);

		ValidationException validationException = new ValidationException();

		if (!pageRow.isPresent())
			validationException.add(new FieldError("pageRowId", getStrings().get("Page is required.")));
		if (!pageRow.get().getRowTypeId().equals(RowTypeId.RESOURCES))
			validationException.add(new FieldError("rowTypeId", getStrings()
					.get(format("Row provided is of type %s, %s is required.", pageRow.get().getRowTypeId(), RowTypeId.RESOURCES))));

		if (validationException.hasErrors())
			throw validationException;

		getDatabase().execute("""
				DELETE FROM page_row_content
				WHERE page_row_id = ?""", pageRowId);

		int contentDisplayOrder = 0;

		for (UUID contentId : contentIds) {
			getDatabase().execute("""
					INSERT INTO page_row_content
					  (page_row_id, content_id, content_display_order)
					VALUES
					  (?, ?, ?)   
					""", pageRowId, contentId, contentDisplayOrder);
			contentDisplayOrder++;
		}
	}

	@Nonnull
	public void updatePageRowGroupSession(@Nonnull UpdatePageRowGroupSessionRequest request,
																				@Nonnull InstitutionId institutionId) {
		requireNonNull(request);

		UUID pageRowId = request.getPageRowId();
		List<UUID> groupSessionIds = request.getGroupSessionIds();

		Optional<PageRow> pageRow = findPageRowById(pageRowId, institutionId);

		ValidationException validationException = new ValidationException();

		if (!pageRow.isPresent())
			validationException.add(new FieldError("pageRowId", getStrings().get("Page is required.")));
		if (!pageRow.get().getRowTypeId().equals(RowTypeId.GROUP_SESSIONS))
			validationException.add(new FieldError("rowTypeId", getStrings()
					.get(format("Row provided is of type %s, %s is required.", pageRow.get().getRowTypeId(), RowTypeId.GROUP_SESSIONS))));

		if (validationException.hasErrors())
			throw validationException;

		getDatabase().execute("""
				DELETE FROM page_row_group_session
				WHERE page_row_id = ?""", pageRowId);

		int groupSessionDisplayOrder = 0;

		for (UUID groupSessionId : groupSessionIds) {
			getDatabase().execute("""
					INSERT INTO page_row_group_session
					   (page_row_id, group_session_id, group_session_display_order)
					 VALUES
					   (?,?,?)   
					""", pageRowId, groupSessionId, groupSessionDisplayOrder);
			groupSessionDisplayOrder++;
		}

	}

	@Nonnull
	public UUID createPageRowContent(@Nonnull CreatePageRowContentRequest request,
																	 @Nonnull InstitutionId institutionId) {
		requireNonNull(request);

		UUID pageSectionId = request.getPageSectionId();
		List<UUID> contentIds = request.getContentIds();
		UUID createdByAccountId = request.getCreatedByAccountId();

		ValidationException validationException = new ValidationException();

		if (pageSectionId == null)
			validationException.add(new FieldError("pageSectionId", getStrings().get("Page Section is required.")));

		if (validationException.hasErrors())
			throw validationException;

		Integer displayOrder = findNextRowDisplayOrderByPageSectionId(pageSectionId);

		CreatePageRowRequest createPageRowRequest = new CreatePageRowRequest();
		createPageRowRequest.setPageSectionId(pageSectionId);
		createPageRowRequest.setCreatedByAccountId(createdByAccountId);
		createPageRowRequest.setDisplayOrder(displayOrder);
		createPageRowRequest.setRowTypeId(RowTypeId.RESOURCES);

		UUID pageRowId = createPageRow(createPageRowRequest, institutionId);
		int contentDisplayOrder = 0;

		for (UUID contentId : contentIds) {
			getDatabase().execute("""
					INSERT INTO page_row_content
					  (page_row_id, content_id, content_display_order)
					VALUES
					  (?, ?, ?)
					""", pageRowId, contentId, contentDisplayOrder);
			contentDisplayOrder++;
		}

		return pageRowId;
	}

	@Nonnull
	public void deletePageRowContent(@Nullable UUID pageRowId,
																	 @Nullable UUID contentId) {
		requireNonNull(pageRowId);
		requireNonNull(contentId);

		getDatabase().execute("""
				DELETE FROM page_row_content
				WHERE page_row_id = ?
				AND content_id = ?
				""", pageRowId, contentId);

		getDatabase().execute("""
				WITH ordered AS (
				  SELECT
				    page_row_content_id,
				    row_number() OVER (PARTITION BY page_row_id ORDER BY content_display_order) - 1 AS new_order
				  FROM page_row_content
				  WHERE page_row_id=?
				)
				UPDATE page_row_content AS prc
				SET content_display_order = ordered.new_order
				FROM ordered
				WHERE prc.page_row_content_id = ordered.page_row_content_id
				AND page_row_id=?
				""", pageRowId, pageRowId);
	}

	@Nonnull
	public Optional<PageRowTagGroup> findPageRowTagGroupByRowId(@Nullable UUID pageRowId) {
		requireNonNull(pageRowId);

		return getDatabase().queryForObject("""
				SELECT *
				FROM v_page_row_tag_group
				WHERE page_row_id = ?
				""", PageRowTagGroup.class, pageRowId);
	}

	@Nonnull
	public Optional<PageRowTag> findPageRowTagByRowId(@Nullable UUID pageRowId) {
		if (pageRowId == null)
			return Optional.empty();

		return getDatabase().queryForObject("""
				SELECT *
				FROM v_page_row_tag
				WHERE page_row_id = ?
				""", PageRowTag.class, pageRowId);
	}

	@Nonnull
	public Optional<PageRowMailingList> findPageRowMailingListByRowId(@Nullable UUID pageRowId) {
		if (pageRowId == null)
			return Optional.empty();

		return getDatabase().queryForObject("""
				SELECT *
				FROM v_page_row_mailing_list
				WHERE page_row_id = ?
				""", PageRowMailingList.class, pageRowId);
	}

	@Nonnull
	public Optional<PageRowCallToAction> findPageRowCallToActionByRowId(@Nullable UUID pageRowId) {
		if (pageRowId == null)
			return Optional.empty();

		return getDatabase().queryForObject("""
				SELECT *
				FROM v_page_row_call_to_action
				WHERE page_row_id = ?
				""", PageRowCallToAction.class, pageRowId);
	}

	@Nonnull
	public List<PageRowMailingList> findPageRowMailingListsByPageId(@Nullable UUID pageId) {
		if (pageId == null)
			return List.of();

		return getDatabase().queryForList("""
				SELECT v.*
				FROM v_page_row_mailing_list AS v
				JOIN v_page_section AS ps
				  ON ps.page_section_id = v.page_section_id
				JOIN v_page AS p
				  ON p.page_id = ps.page_id
				WHERE p.page_id = ?
				ORDER BY ps.display_order, v.display_order, v.created
				""", PageRowMailingList.class, pageId);
	}

	@Nonnull
	public Optional<TagGroup> findTagGroupByRowId(@Nullable UUID pageRowId) {
		requireNonNull(pageRowId);

		return getDatabase().queryForObject("""
				SELECT tg.*
				FROM v_page_row_tag_group vp, tag_group tg
				WHERE vp.tag_group_id = tg.tag_group_id
				AND page_row_id = ?
				""", TagGroup.class, pageRowId);
	}

	@Nonnull
	public UUID createPageTagGroup(@Nonnull CreatePageRowTagGroupRequest request,
																 @Nonnull InstitutionId institutionId) {
		requireNonNull(request);

		UUID pageRowTagGroupId = UUID.randomUUID();
		UUID pageSectionId = request.getPageSectionId();
		String tagGroupId = trimToNull(request.getTagGroupId());
		UUID createdByAccountId = request.getCreatedByAccountId();

		ValidationException validationException = new ValidationException();

		if (pageSectionId == null)
			validationException.add(new FieldError("pageSectionId", getStrings().get("Page Section is required.")));
		if (tagGroupId == null)
			validationException.add(new FieldError("tagGroupId", getStrings().get("Tag group is required.")));
		if (createdByAccountId == null)
			validationException.add(new FieldError("createdByAccountId", getStrings().get("Created by account is required.")));

		if (validationException.hasErrors())
			throw validationException;

		Integer displayOrder = getDatabase().queryForObject("""
				SELECT COALESCE(MAX(display_order) + 1, 0)
				FROM v_page_row
				WHERE page_section_id = ?
				""", Integer.class, pageSectionId).get();

		CreatePageRowRequest createPageRowRequest = new CreatePageRowRequest();
		createPageRowRequest.setPageSectionId(pageSectionId);
		createPageRowRequest.setCreatedByAccountId(createdByAccountId);
		createPageRowRequest.setDisplayOrder(displayOrder);
		createPageRowRequest.setRowTypeId(RowTypeId.TAG_GROUP);

		UUID pageRowId = createPageRow(createPageRowRequest, institutionId);

		getDatabase().execute("""
				INSERT INTO page_row_tag_group
				  (page_row_tag_group_id, page_row_id, tag_group_id)
				VALUES
				  (?,?,?)
				""", pageRowTagGroupId, pageRowId, tagGroupId);

		return pageRowId;
	}

	@Nonnull
	public void updatePageTagGroup(@Nonnull UpdatePageRowTagGroupRequest request,
																 @Nonnull InstitutionId institutionId) {
		requireNonNull(request);

		UUID pageRowId = request.getPageRowId();
		String tagGroupId = trimToNull(request.getTagGroupId());

		ValidationException validationException = new ValidationException();

		Optional<PageRow> pageRow = findPageRowById(pageRowId, institutionId);

		if (!pageRow.isPresent())
			validationException.add(new FieldError("pageRow", getStrings().get("Page not found.")));
		if (tagGroupId == null)
			validationException.add(new FieldError("tagGroupId", getStrings().get("Tag Group not found.")));

		if (validationException.hasErrors())
			throw validationException;

		getDatabase().execute("""
				UPDATE page_row_tag_group
				SET tag_group_id=?
				WHERE page_row_id=?
				""", tagGroupId, pageRowId);
	}

	public UUID createPageTag(@Nonnull CreatePageRowTagRequest request,
														@Nonnull InstitutionId institutionId) {
		requireNonNull(request);

		UUID pageRowTagGroupId = UUID.randomUUID();
		UUID pageSectionId = request.getPageSectionId();
		UUID createdByAccountId = request.getCreatedByAccountId();
		String tagId = trimToNull(request.getTagId());

		ValidationException validationException = new ValidationException();

		if (pageSectionId == null)
			validationException.add(new FieldError("pageSectionId", getStrings().get("Page Section is required.")));
		if (tagId == null)
			validationException.add(new FieldError("tagId", getStrings().get("Tag is required.")));
		if (createdByAccountId == null)
			validationException.add(new FieldError("createdByAccountId", getStrings().get("Created by account is required.")));

		if (validationException.hasErrors())
			throw validationException;

		Integer displayOrder = getDatabase().queryForObject("""
				SELECT COALESCE(MAX(display_order) + 1, 0)
				FROM v_page_row
				WHERE page_section_id = ?
				""", Integer.class, pageSectionId).get();

		CreatePageRowRequest createPageRowRequest = new CreatePageRowRequest();
		createPageRowRequest.setPageSectionId(pageSectionId);
		createPageRowRequest.setCreatedByAccountId(createdByAccountId);
		createPageRowRequest.setDisplayOrder(displayOrder);
		createPageRowRequest.setRowTypeId(RowTypeId.TAG);

		UUID pageRowId = createPageRow(createPageRowRequest, institutionId);

		getDatabase().execute("""
				INSERT INTO page_row_tag
				  (page_row_tag_id, page_row_id, tag_id)
				VALUES
				  (?,?,?)
				""", pageRowTagGroupId, pageRowId, tagId);

		return pageRowId;
	}

	@Nonnull
	public void updatePageTag(@Nonnull UpdatePageRowTagRequest request,
														@Nonnull InstitutionId institutionId) {
		requireNonNull(request);

		UUID pageRowId = request.getPageRowId();
		String tagId = trimToNull(request.getTagId());

		ValidationException validationException = new ValidationException();

		Optional<PageRow> pageRow = findPageRowById(pageRowId, institutionId);

		if (!pageRow.isPresent())
			validationException.add(new FieldError("pageRow", getStrings().get("Page not found.")));
		if (tagId == null)
			validationException.add(new FieldError("tagId", getStrings().get("Tag not found.")));

		if (validationException.hasErrors())
			throw validationException;

		getDatabase().execute("""
				UPDATE page_row_tag
				SET tag_id=?
				WHERE page_row_id=?
				""", tagId, pageRowId);
	}

	public UUID createPageRowMailingList(@Nonnull CreatePageRowMailingListRequest request) {
		requireNonNull(request);

		UUID pageRowMailingListId = UUID.randomUUID();
		UUID pageSectionId = request.getPageSectionId();
		InstitutionId institutionId = request.getInstitutionId();
		UUID createdByAccountId = request.getCreatedByAccountId();
		String title = trimToEmpty(request.getTitle());
		String description = trimToEmpty(request.getDescription());

		ValidationException validationException = new ValidationException();

		if (pageSectionId == null)
			validationException.add(new FieldError("pageSectionId", getStrings().get("Page Section is required.")));
		if (institutionId == null)
			validationException.add(new FieldError("institutionId", getStrings().get("Institution ID is required.")));
		if (createdByAccountId == null)
			validationException.add(new FieldError("createdByAccountId", getStrings().get("Created by account is required.")));

		if (validationException.hasErrors())
			throw validationException;

		Integer displayOrder = getDatabase().queryForObject("""
				SELECT COALESCE(MAX(display_order) + 1, 0)
				FROM v_page_row
				WHERE page_section_id = ?
				""", Integer.class, pageSectionId).get();

		CreatePageRowRequest createPageRowRequest = new CreatePageRowRequest();
		createPageRowRequest.setPageSectionId(pageSectionId);
		createPageRowRequest.setCreatedByAccountId(createdByAccountId);
		createPageRowRequest.setDisplayOrder(displayOrder);
		createPageRowRequest.setRowTypeId(RowTypeId.MAILING_LIST);

		UUID pageRowId = createPageRow(createPageRowRequest, institutionId);
		UUID mailingListId = UUID.randomUUID();

		getDatabase().execute("""
				INSERT INTO mailing_list (
					mailing_list_id,
					institution_id,
					created_by_account_id
				) VALUES (?,?,?)
				""", mailingListId, institutionId, createdByAccountId);

		getDatabase().execute("""
				INSERT INTO page_row_mailing_list (
					page_row_mailing_list_id,
					page_row_id,
					mailing_list_id,
					title,
					description
				) VALUES (?,?,?,?,?)
				""", pageRowMailingListId, pageRowId, mailingListId, title, description);

		return pageRowId;
	}

	@Nonnull
	public UUID createPageRowCallToAction(@Nonnull CreatePageRowCallToActionRequest request,
																			 @Nonnull RowTypeId rowTypeId) {
		requireNonNull(request);
		requireNonNull(rowTypeId);

		UUID pageRowCallToActionId = UUID.randomUUID();
		UUID pageSectionId = request.getPageSectionId();
		InstitutionId institutionId = request.getInstitutionId();
		UUID createdByAccountId = request.getCreatedByAccountId();
		String headline = trimToEmpty(request.getHeadline());
		String description = trimToEmpty(request.getDescription());
		String buttonText = trimToEmpty(request.getButtonText());
		String buttonUrl = trimToEmpty(request.getButtonUrl());
		UUID imageFileUploadId = isValidUUID(request.getImageFileUploadId()) ? UUID.fromString(request.getImageFileUploadId()) : null;

		ValidationException validationException = new ValidationException();

		if (pageSectionId == null)
			validationException.add(new FieldError("pageSectionId", getStrings().get("Page Section is required.")));
		if (institutionId == null)
			validationException.add(new FieldError("institutionId", getStrings().get("Institution ID is required.")));
		if (createdByAccountId == null)
			validationException.add(new FieldError("createdByAccountId", getStrings().get("Created by account is required.")));
		if (!rowTypeId.equals(RowTypeId.CALL_TO_ACTION_BLOCK) && !rowTypeId.equals(RowTypeId.CALL_TO_ACTION_FULL_WIDTH))
			validationException.add(new FieldError("rowTypeId", getStrings().get("A valid CTA row type is required.")));
		if (trimToNull(buttonUrl) != null && !isValidPageCallToActionUrl(buttonUrl))
			validationException.add(new FieldError("buttonUrl", getStrings().get("Button URL must be an HTTP(S) URL or a same-origin relative URL.")));

		if (validationException.hasErrors())
			throw validationException;

		Integer displayOrder = getDatabase().queryForObject("""
				SELECT COALESCE(MAX(display_order) + 1, 0)
				FROM v_page_row
				WHERE page_section_id = ?
				""", Integer.class, pageSectionId).get();

		CreatePageRowRequest createPageRowRequest = new CreatePageRowRequest();
		createPageRowRequest.setPageSectionId(pageSectionId);
		createPageRowRequest.setCreatedByAccountId(createdByAccountId);
		createPageRowRequest.setDisplayOrder(displayOrder);
		createPageRowRequest.setRowTypeId(rowTypeId);

		UUID pageRowId = createPageRow(createPageRowRequest, institutionId);

		getDatabase().execute("""
				INSERT INTO page_row_call_to_action (
					page_row_call_to_action_id,
					page_row_id,
					headline,
					description,
					button_text,
					button_url,
					image_file_upload_id
				) VALUES (?,?,?,?,?,?,?)
				""", pageRowCallToActionId, pageRowId, headline, description, buttonText, buttonUrl, imageFileUploadId);

		return pageRowId;
	}

	@Nonnull
	public void updatePageRowMailingList(@Nonnull UpdatePageRowMailingListRequest request,
																			 @Nonnull InstitutionId institutionId) {
		requireNonNull(request);

		UUID pageRowId = request.getPageRowId();
		UUID mailingListId = request.getMailingListId();
		String title = trimToEmpty(request.getTitle());
		String description = trimToEmpty(request.getDescription());

		ValidationException validationException = new ValidationException();

		Optional<PageRow> pageRow = findPageRowById(pageRowId, institutionId);

		if (!pageRow.isPresent())
			validationException.add(new FieldError("pageRow", getStrings().get("Page not found.")));
		if (mailingListId == null)
			validationException.add(new FieldError("mailingListId", getStrings().get("Mailing List ID not found.")));

		if (validationException.hasErrors())
			throw validationException;

		getDatabase().execute("""
				UPDATE page_row_mailing_list
				SET mailing_list_id=?, title=?, description=?
				WHERE page_row_id=?
				""", mailingListId, title, description, pageRowId);
	}

	public void updatePageRowCallToAction(@Nonnull UpdatePageRowCallToActionRequest request,
																			 @Nonnull InstitutionId institutionId,
																			 @Nonnull RowTypeId expectedRowTypeId) {
		requireNonNull(request);
		requireNonNull(institutionId);
		requireNonNull(expectedRowTypeId);

		UUID pageRowId = request.getPageRowId();
		String headline = trimToEmpty(request.getHeadline());
		String description = trimToEmpty(request.getDescription());
		String buttonText = trimToEmpty(request.getButtonText());
		String buttonUrl = trimToEmpty(request.getButtonUrl());
		UUID imageFileUploadId = isValidUUID(request.getImageFileUploadId()) ? UUID.fromString(request.getImageFileUploadId()) : null;

		ValidationException validationException = new ValidationException();

		Optional<PageRow> pageRow = findPageRowById(pageRowId, institutionId);

		if (!pageRow.isPresent())
			validationException.add(new FieldError("pageRow", getStrings().get("Page row not found.")));
		else if (!pageRow.get().getRowTypeId().equals(expectedRowTypeId))
			validationException.add(new FieldError("pageRow", getStrings()
					.get(format("Row provided is of type %s, %s is required.", pageRow.get().getRowTypeId(), expectedRowTypeId))));
		if (trimToNull(buttonUrl) != null && !isValidPageCallToActionUrl(buttonUrl))
			validationException.add(new FieldError("buttonUrl", getStrings().get("Button URL must be an HTTP(S) URL or a same-origin relative URL.")));

		if (validationException.hasErrors())
			throw validationException;

		getDatabase().execute("""
				UPDATE page_row_call_to_action
				SET headline=?, description=?, button_text=?, button_url=?, image_file_upload_id=?
				WHERE page_row_id=?
				""", headline, description, buttonText, buttonUrl, imageFileUploadId, pageRowId);
	}

	@Nonnull
	public List<PageRowGroupSession> findPageRowGroupSessionByPageRowId(@Nullable UUID pageRowId) {
		requireNonNull(pageRowId);

		return getDatabase().queryForList("""
				SELECT *
				FROM v_page_row_group_session
				WHERE page_row_id = ?
				ORDER BY group_session_display_order ASC
				""", PageRowGroupSession.class, pageRowId);
	}

	@Nonnull
	public List<GroupSession> findGroupSessionsByPageRowId(@Nullable UUID pageRowId,
																												 @Nullable Boolean includeOnlyAdded) {
		requireNonNull(pageRowId);
		requireNonNull(includeOnlyAdded);

		List<Object> parameters = new ArrayList<>();
		StringBuilder query = new StringBuilder("""
				SELECT vgs.*
				FROM v_page_row_group_session vp, v_group_session vgs
				WHERE vp.group_session_id = vgs.group_session_id
				AND page_row_id = ?
				""");

		parameters.add(pageRowId);

		if (includeOnlyAdded) {
			query.append("""
					AND vgs.group_session_status_id = ?
					AND (
					  vgs.start_date_time IS NULL
					  OR vgs.start_date_time >= (CURRENT_TIMESTAMP AT TIME ZONE vgs.time_zone)
					)
					""");
			parameters.add(GroupSessionStatusId.ADDED);
		}

		query.append(" ORDER BY vp.group_session_display_order");

		return getDatabase().queryForList(query.toString(), GroupSession.class, parameters.toArray());

	}

	@Nonnull
	public UUID createPageRowGroupSession(@Nonnull CreatePageRowGroupSessionRequest request,
																				@Nonnull InstitutionId institutionId) {
		requireNonNull(request);

		UUID pageSectionId = request.getPageSectionId();
		UUID createdByAccountId = request.getCreatedByAccountId();
		List<UUID> groupSessionIds = request.getGroupSessionIds();

		ValidationException validationException = new ValidationException();

		if (pageSectionId == null)
			validationException.add(new FieldError("pageSectionId", getStrings().get("Could not find Page Section")));

		if (validationException.hasErrors())
			throw validationException;

		Integer displayOrder = findNextRowDisplayOrderByPageSectionId(pageSectionId);

		CreatePageRowRequest createPageRowRequest = new CreatePageRowRequest();
		createPageRowRequest.setPageSectionId(pageSectionId);
		createPageRowRequest.setCreatedByAccountId(createdByAccountId);
		createPageRowRequest.setDisplayOrder(displayOrder);
		createPageRowRequest.setRowTypeId(RowTypeId.GROUP_SESSIONS);

		UUID pageRowId = createPageRow(createPageRowRequest, institutionId);
		int groupSessionDisplayOrder = 0;

		for (UUID groupSessionId : groupSessionIds) {
			getDatabase().execute("""
					INSERT INTO page_row_group_session
					   (page_row_id, group_session_id, group_session_display_order)
					 VALUES
					   (?,?,?)
					""", pageRowId, groupSessionId, groupSessionDisplayOrder);
			groupSessionDisplayOrder++;
		}

		return pageRowId;
	}

	@Nonnull
	public void deletePageRowGroupSession(@Nullable UUID pageRowId,
																				@Nullable UUID groupSessionId) {
		requireNonNull(pageRowId);
		requireNonNull(groupSessionId);

		getLogger().debug(format("DELETE %s and %s", pageRowId, groupSessionId));
		getDatabase().execute("""
				DELETE FROM page_row_group_session
				WHERE page_row_id = ?
				AND group_session_id = ?
				""", pageRowId, groupSessionId);

		getDatabase().execute("""
				WITH ordered AS (
				  SELECT
				    page_row_group_session_id,
				    row_number() OVER (PARTITION BY page_row_id ORDER BY group_session_display_order) - 1 AS new_order
				  FROM page_row_group_session
				  WHERE page_row_id=?
				)
				UPDATE page_row_group_session AS prgs
				SET group_session_display_order = ordered.new_order
				FROM ordered
				WHERE prgs.page_row_group_session_id = ordered.page_row_group_session_id
				AND page_row_id=?;
				""", pageRowId, pageRowId);
	}

	@Nonnull
	public FileUploadResult createPageFileUpload(@Nonnull CreateFileUploadRequest request,
																							 @Nonnull String storagePrefixKey) {
		requireNonNull(request);

		ValidationException validationException = new ValidationException();

		if (request.getAccountId() == null)
			validationException.add(new FieldError("accountId", getStrings().get("Account ID is required.")));

		if (validationException.hasErrors())
			throw validationException;

		// Make a separate instance so we don't mutate the request passed into this method
		CreateFileUploadRequest fileUploadRequest = new CreateFileUploadRequest();
		fileUploadRequest.setAccountId(request.getAccountId());
		fileUploadRequest.setContentType(request.getContentType());
		fileUploadRequest.setFilename(request.getFilename());
		fileUploadRequest.setPublicRead(true);
		fileUploadRequest.setStorageKeyPrefix(storagePrefixKey);
		fileUploadRequest.setFileUploadTypeId(request.getFileUploadTypeId());
		fileUploadRequest.setMetadata(Map.of(
				"account-id", request.getAccountId().toString()
		));
		fileUploadRequest.setFilesize(request.getFilesize());

		FileUploadResult fileUploadResult = getSystemService().createFileUpload(fileUploadRequest);

		return fileUploadResult;
	}

	@Nonnull
	public List<PageLocation> findPageLocations() {
		return getDatabase().queryForList("SELECT * FROM page_location ORDER BY display_order", PageLocation.class);
	}

	@Nonnull
	public FindResult<Page> findPublishedPages(@Nonnull FindPublishedPagesRequest request) {
		requireNonNull(request);
		ValidationException validationException = new ValidationException();
		if (request.getInstitutionId() == null)
			validationException.add(new FieldError("institutionId", getStrings().get("Institution is required.")));
		if (request.getPageLocationId() == null)
			validationException.add(new FieldError("pageLocationId", getStrings().get("Page location is required.")));
		if (validationException.hasErrors())
			throw validationException;

		int pageNumber = request.getPageNumber() == null ? 0 : Math.max(0, request.getPageNumber());
		int pageSize = request.getPageSize() == null || request.getPageSize() <= 0 ? 25 : Math.min(100, request.getPageSize());
		long offset = (long) pageNumber * pageSize;
		String searchQuery = trimToNull(request.getSearchQuery());
		List<Object> parameters = new ArrayList<>();
		parameters.add(request.getInstitutionId());
		parameters.add(PageStatusId.LIVE);
		parameters.add(request.getPageLocationId());
		StringBuilder predicate = new StringBuilder("WHERE institution_id = ? AND page_status_id = ? AND page_location_id = ? ");
		if (searchQuery != null) {
			predicate.append("AND (name ILIKE ? OR headline ILIKE ? OR url_name ILIKE ?) ");
			for (int i = 0; i < 3; i++)
				parameters.add(format("%%%s%%", searchQuery));
		}

		// A separate count keeps totals correct even beyond the final result page.
		Integer totalCount = getDatabase().queryForObject("SELECT COUNT(*) FROM v_page " + predicate, Integer.class,
				parameters.toArray()).orElse(0);
		parameters.add(pageSize);
		parameters.add(offset);
		List<Page> pages = getDatabase().queryForList("SELECT * FROM v_page " + predicate
				+ "ORDER BY LOWER(name), page_id LIMIT ? OFFSET ?", Page.class, parameters.toArray());
		return new FindResult<>(pages, totalCount);
	}

	@Nonnull
	public List<PageSiteLocation> findAllPageSiteLocations(@Nullable InstitutionId institutionId) {
		if (institutionId == null)
			return List.of();

		return getDatabase().queryForList("""
				SELECT psl.*, p.headline, p.description, p.url_name, p.image_file_upload_id, p.image_alt_text, p.image_url
				FROM v_page p, page_site_location psl
				WHERE p.page_id = psl.page_id
				AND p.institution_id=?
				AND NOW() >= COALESCE(psl.publish_start_date, '-infinity'::TIMESTAMPTZ)
				AND NOW() < COALESCE(psl.publish_end_date, 'infinity'::TIMESTAMPTZ)
				AND p.page_status_id = ?
				ORDER BY psl.site_location_id, psl.display_order
				""", PageSiteLocation.class, institutionId, PageStatusId.LIVE);
	}

	@Nonnull
	public List<PageSiteLocation> findAllPagesBySiteLocation(@Nullable SiteLocationId siteLocationId,
																													 @Nullable InstitutionId institutionId) {
		if (siteLocationId == null || institutionId == null)
			return List.of();

		return getDatabase().queryForList("""
				SELECT psl.*, p.headline, p.description, p.url_name, p.image_file_upload_id, p.image_alt_text, p.image_url
				FROM v_page p, page_site_location psl
				WHERE p.page_id = psl.page_id
				AND p.institution_id=?
				AND psl.site_location_id=?
				AND NOW() >= COALESCE(psl.publish_start_date, '-infinity'::TIMESTAMPTZ)
				AND NOW() < COALESCE(psl.publish_end_date, 'infinity'::TIMESTAMPTZ)
				AND p.page_status_id = ?
				ORDER BY psl.site_location_id, psl.display_order
				""", PageSiteLocation.class, institutionId, siteLocationId, PageStatusId.LIVE);
	}

	@Nonnull
	public List<PageSiteLocation> findLivePageSiteLocationsByPageId(@Nullable UUID pageId,
																																	@Nullable InstitutionId institutionId) {
		if (pageId == null || institutionId == null)
			return List.of();

		return getDatabase().queryForList("""
				SELECT psl.*, p.headline, p.description, p.url_name, p.image_file_upload_id, p.image_alt_text, p.image_url
				FROM v_page p, page_site_location psl
				WHERE p.page_id = psl.page_id
				AND p.institution_id=?
				AND NOW() >= COALESCE(psl.publish_start_date, '-infinity'::TIMESTAMPTZ)
				AND NOW() < COALESCE(psl.publish_end_date, 'infinity'::TIMESTAMPTZ)
				AND p.page_status_id=?
				AND p.page_id=?
				ORDER BY psl.site_location_id, psl.display_order
				""", PageSiteLocation.class, institutionId, PageStatusId.LIVE, pageId);
	}

	@Nonnull
	public List<NavigationItem> findPageNavigationItemsBySiteLocationId(@Nullable SiteLocationId siteLocationId,
																																			@Nullable InstitutionId institutionId) {
		if (siteLocationId == null || institutionId == null)
			return Collections.emptyList();

		return getDatabase().queryForList("""
					SELECT
					  ('/pages/' || p.url_name) as url,
					  ifu.url AS image_url,
					  p.name,
					  p.page_id,
					  p.url_name AS page_url_name,
					  psl.short_description
					FROM
					  page p, page_site_location psl, file_upload ifu
					WHERE
					  p.page_id=psl.page_id
					  AND p.image_file_upload_id=ifu.file_upload_id
					  AND p.deleted_flag = FALSE
						AND NOW() >= COALESCE(psl.publish_start_date, '-infinity'::TIMESTAMPTZ)
						AND NOW() < COALESCE(psl.publish_end_date, 'infinity'::TIMESTAMPTZ)
					  AND p.institution_id=?
					  AND psl.site_location_id=?
					  AND p.page_status_id=?
					ORDER BY
					  psl.display_order
				""", NavigationItem.class, institutionId, siteLocationId, PageStatusId.LIVE);
	}

	@Nonnull
	public FindResult<Page> findAllPagesByInstitutionId(@Nonnull FindPagesRequest request) {
		requireNonNull(request);

		InstitutionId institutionId = request.getInstitutionId();
		Integer pageNumber = request.getPageNumber();
		Integer pageSize = request.getPageSize();
		String searchQuery = trimToNull(request.getSearchQuery());
		FindPagesRequest.OrderBy orderBy = request.getOrderBy() == null ? FindPagesRequest.OrderBy.CREATED_DESC : request.getOrderBy();
		final int DEFAULT_PAGE_SIZE = 25;
		final int MAXIMUM_PAGE_SIZE = 100;

		if (pageNumber == null || pageNumber < 0)
			pageNumber = 0;

		if (pageSize == null || pageSize <= 0)
			pageSize = DEFAULT_PAGE_SIZE;
		else if (pageSize > MAXIMUM_PAGE_SIZE)
			pageSize = MAXIMUM_PAGE_SIZE;

		Integer limit = pageSize;
		Integer offset = pageNumber * pageSize;
		List<Object> parameters = new ArrayList<>();

		StringBuilder query = new StringBuilder("""
						WITH page_ml AS (
						  SELECT DISTINCT ps.page_id, prml.mailing_list_id
						  FROM page_section ps
						  JOIN page_row pr
						    ON pr.page_section_id = ps.page_section_id
						   AND pr.deleted_flag = false
						  JOIN page_row_mailing_list prml
						    ON prml.page_row_id = pr.page_row_id
						  WHERE ps.deleted_flag = false
						),
						page_mle AS (
						  SELECT pml.page_id, COUNT(mle.mailing_list_entry_id) AS mailing_list_entry_count
						  FROM page_ml pml
						  JOIN mailing_list_entry mle
						    ON mle.mailing_list_id = pml.mailing_list_id
						   AND mle.mailing_list_entry_status_id = 'SUBSCRIBED'
						  GROUP BY pml.page_id
						)
						SELECT
						  vp.*,
						  COALESCE(pm.mailing_list_entry_count, 0) AS mailing_list_entry_count,
						  COUNT(vp.page_id) OVER() AS total_count
						FROM v_page vp
						LEFT JOIN page_mle pm ON pm.page_id = vp.page_id
				""");

		query.append("WHERE vp.institution_id = ? AND vp.page_status_id != ? ");
		parameters.add(institutionId);
		parameters.add(PageStatusId.COPY_FOR_EDITING);

		if (searchQuery != null) {
			query.append("AND (vp.name ILIKE ? OR vp.url_name ILIKE ?) ");
			parameters.add(format("%%%s%%", searchQuery));
			parameters.add(format("%%%s%%", searchQuery));
		}

		query.append("ORDER BY ");

		if (orderBy == FindPagesRequest.OrderBy.CREATED_DESC)
			query.append("vp.created DESC ");
		else if (orderBy == FindPagesRequest.OrderBy.CREATED_ASC)
			query.append("vp.created  ASC ");

		query.append("LIMIT ? OFFSET ? ");

		parameters.add(limit);
		parameters.add(offset);

		List<PageWithTotalCount> pages = getDatabase().queryForList(query.toString(), PageWithTotalCount.class, parameters.toArray());

		FindResult<? extends Page> findResult = new FindResult<>(pages, pages.size() == 0 ? 0 : pages.get(0).getTotalCount());

		return (FindResult<Page>) findResult;

	}

	@Nonnull
	static UUID pageRowAnchorIdForDuplicate(@Nonnull UUID sourcePageRowAnchorId,
														 @Nonnull UUID newPageRowId,
														 boolean copyForEditing) {
		requireNonNull(sourcePageRowAnchorId);
		requireNonNull(newPageRowId);

		return copyForEditing ? sourcePageRowAnchorId : newPageRowId;
	}

	private void copyPageRowRecords(@Nonnull UUID sourcePageRowId,
																	@Nonnull UUID destinationPageRowId,
																	@Nonnull UUID destinationPageRowAnchorId,
																	@Nonnull UUID destinationPageSectionId,
																	@Nullable String destinationName,
																	@Nonnull Integer destinationDisplayOrder,
																	@Nonnull UUID createdByAccountId) {
		requireNonNull(sourcePageRowId);
		requireNonNull(destinationPageRowId);
		requireNonNull(destinationPageRowAnchorId);
		requireNonNull(destinationPageSectionId);
		requireNonNull(destinationDisplayOrder);
		requireNonNull(createdByAccountId);

		getDatabase().execute("""
				INSERT INTO page_row
				(page_row_id,page_row_anchor_id,page_section_id,row_type_id,name,background_color_id,padding_id,padding_top_id,padding_bottom_id,deleted_flag,display_order,created_by_account_id)
				SELECT ?, ?, ?, row_type_id, ?, background_color_id, padding_id, padding_top_id, padding_bottom_id, deleted_flag, ?, ?
				FROM page_row
				WHERE page_row_id = ?
				""", destinationPageRowId, destinationPageRowAnchorId, destinationPageSectionId, destinationName,
				destinationDisplayOrder, createdByAccountId, sourcePageRowId);

		getDatabase().execute("""
				INSERT INTO page_row_column
				(page_row_id,headline,description,image_file_upload_id,image_alt_text,use_placeholder_image,column_display_order,content_order_id)
				SELECT ?,headline,description,image_file_upload_id,image_alt_text,use_placeholder_image,column_display_order,content_order_id
				FROM page_row_column
				WHERE page_row_id = ?
				""", destinationPageRowId, sourcePageRowId);

		getDatabase().execute("""
				INSERT INTO page_row_group_session
				(page_row_id,group_session_id,group_session_display_order)
				SELECT ?,group_session_id,group_session_display_order
				FROM page_row_group_session
				WHERE page_row_id = ?
				""", destinationPageRowId, sourcePageRowId);

		getDatabase().execute("""
				INSERT INTO page_row_content
				(page_row_id, content_id, content_display_order)
				SELECT ?, content_id, content_display_order
				FROM page_row_content
				WHERE page_row_id = ?
				""", destinationPageRowId, sourcePageRowId);

		getDatabase().execute("""
				INSERT INTO page_row_tag_group
				(page_row_id, tag_group_id)
				SELECT ?, tag_group_id
				FROM page_row_tag_group
				WHERE page_row_id = ?
				""", destinationPageRowId, sourcePageRowId);

		getDatabase().execute("""
				INSERT INTO page_row_tag
				(page_row_id, tag_id)
				SELECT ?, tag_id
				FROM page_row_tag
				WHERE page_row_id = ?
				""", destinationPageRowId, sourcePageRowId);

		getDatabase().execute("""
				INSERT INTO page_row_mailing_list
				(page_row_id, mailing_list_id, title, description)
				SELECT ?, mailing_list_id, title, description
				FROM page_row_mailing_list
				WHERE page_row_id = ?
				""", destinationPageRowId, sourcePageRowId);

		getDatabase().execute("""
				INSERT INTO page_row_call_to_action
				(page_row_id, headline, description, button_text, button_url, image_file_upload_id)
				SELECT ?, headline, description, button_text, button_url, image_file_upload_id
				FROM page_row_call_to_action
				WHERE page_row_id = ?
				""", destinationPageRowId, sourcePageRowId);
	}

	@Nonnull
	public UUID duplicatePage(@Nonnull DuplicatePageRequest request,
														@Nonnull InstitutionId institutionId) {
		requireNonNull(request);

		UUID newPageId = UUID.randomUUID();
		UUID newPageSectionId;
		UUID newPageRowId;
		UUID accountId = request.getCreatedByAccountId();
		UUID pageId = request.getPageId();
		UUID parentPageId = null;
		UUID pageGroupId = null;
		String name = trimToNull(request.getName());
		String urlName = trimToNull(request.getUrlName());
		Boolean copyForEditing = Boolean.TRUE.equals(request.getCopyForEditing());
		PageStatusId pageStatusId = request.getPageStatusId();
		ValidationException validationException = new ValidationException();

		if (copyForEditing)
			// Serialize copying with live settings saves before reading the metadata to copy.
			getDatabase().queryForObject("""
					SELECT page_id FROM page
					WHERE page_id = ? AND institution_id = ? AND deleted_flag = FALSE
					FOR UPDATE
					""", UUID.class, pageId, institutionId);

		Optional<Page> page = findPageById(pageId, institutionId, true);

		if (!page.isPresent())
			validationException.add(new FieldError("pageId", getStrings().get("Could not find page.")));
		else if (copyForEditing && page.get().getPageStatusId() != PageStatusId.LIVE)
			validationException.add(new FieldError("pageId", getStrings().get(
					"Could not edit this page because its published version has changed. Please close this window and re-edit the page.")));

		if (!copyForEditing) {
			if (name == null)
				validationException.add(new FieldError("name", getStrings().get("Name is required.")));
			else if (nameExistsForInstitutionId(name, institutionId, null))
				validationException.add(new FieldError("name", getStrings().get("Name already exists.")));

			if (urlName == null)
				validationException.add(new FieldError("urlName", getStrings().get("Friendly URL name is required.")));
			else if (WebUtility.urlNameContainsIllegalCharacters(urlName) || !isValidUrlSubdirectory(urlName))
				validationException.add(new FieldError("urlName", getStrings().get("Not a valid Friendly URL")));
			else if (urlNameExistsForInstitutionId(urlName, institutionId, null))
				validationException.add(new FieldError("urlName", getStrings().get("Friendly URL name is already in use.")));

		}

		if (validationException.hasErrors())
			throw validationException;

		if (copyForEditing) {
			name = page.get().getName();
			urlName = page.get().getUrlName();
			parentPageId = page.get().getPageId();
			pageGroupId = page.get().getPageGroupId();
		} else {
			// Standalone duplicates should start a brand-new page group.
			pageGroupId = newPageId;
		}

		createPageGroupIfMissing(pageGroupId);

		getDatabase().execute("""
				INSERT INTO page
				(page_id,name,url_name,page_status_id,headline,description,image_file_upload_id,
				 image_alt_text,published_date,deleted_flag,institution_id,created_by_account_id, parent_page_id, page_group_id, page_location_id, has_been_published)
				SELECT ?,?,?,?,headline,description,image_file_upload_id,
				       image_alt_text,CASE WHEN ? THEN published_date ELSE NULL END,deleted_flag,institution_id,?,?, ?,page_location_id,
				       CASE WHEN ? THEN has_been_published ELSE FALSE END
				FROM page
				WHERE page_id=?
				""", newPageId, name, urlName.toLowerCase(Locale.ROOT), pageStatusId, copyForEditing, accountId, parentPageId, pageGroupId, copyForEditing, pageId);

		List<PageSection> pageSections = findPageSectionsByPageId(pageId, institutionId);
		List<PageRow> pageRows;

		getDatabase().execute("""
				INSERT INTO page_site_location
				(page_id, site_location_id, display_order, publish_start_date, publish_end_date, call_to_action, created_by_account_id, short_description)
				SELECT ?, site_location_id, display_order, publish_start_date, publish_end_date, call_to_action, ?, short_description
				FROM page_site_location
				WHERE page_id = ?
				""", newPageId, accountId, pageId);

		for (PageSection pageSection : pageSections) {
			newPageSectionId = UUID.randomUUID();

			getDatabase().execute("""
					INSERT INTO page_section
					(page_section_id,page_id,name,headline,description,
					 background_color_id,deleted_flag,display_order,created_by_account_id)
					 SELECT ?,?,name,headline,description,
					        background_color_id,deleted_flag,display_order,?
					 FROM page_section
					 WHERE page_section_id=?
					""", newPageSectionId, newPageId, accountId, pageSection.getPageSectionId());

			pageRows = findPageRowsBySectionId(pageSection.getPageSectionId(), institutionId);

			for (PageRow pageRow : pageRows) {
				newPageRowId = UUID.randomUUID();
				UUID newPageRowAnchorId = pageRowAnchorIdForDuplicate(
						pageRow.getPageRowAnchorId(), newPageRowId, copyForEditing);

				copyPageRowRecords(pageRow.getPageRowId(), newPageRowId, newPageRowAnchorId, newPageSectionId,
						pageRow.getName(), pageRow.getDisplayOrder(), accountId);
			}
		}

		return newPageId;
	}

	@Nonnull
	public List<Page> findPagesByMailingListEntryId(@Nullable UUID mailingListEntryId) {
		if (mailingListEntryId == null)
			return List.of();

		return getDatabase().queryForList("""
				WITH groups AS (
				  SELECT DISTINCT p.page_group_id
				  FROM mailing_list_entry mle
				  JOIN page_row_mailing_list prml USING (mailing_list_id)
				  JOIN page_row      pr  ON pr.page_row_id = prml.page_row_id AND pr.deleted_flag = FALSE
				  JOIN page_section  ps  ON ps.page_section_id = pr.page_section_id AND ps.deleted_flag = FALSE
				  JOIN page          p   ON p.page_id = ps.page_id AND p.deleted_flag = FALSE
				  WHERE mle.mailing_list_entry_id = ?
				)
				SELECT DISTINCT ON (p.page_group_id)
				       p.*
				FROM v_page p
				JOIN groups g ON g.page_group_id = p.page_group_id
				WHERE p.deleted_flag = FALSE
				ORDER BY
				  p.page_group_id,
				  (p.page_status_id = ?) DESC,                    -- prefer LIVE
				  p.published_date DESC NULLS LAST,                    -- newest LIVE first
				  COALESCE(p.last_updated, p.created) DESC,            -- otherwise latest activity
				  p.created DESC;
				""", Page.class, mailingListEntryId, PageStatusId.LIVE);
	}

	@Nonnull
	protected Database getDatabase() {
		return this.databaseProvider.get();
	}

	protected void createPageGroupIfMissing(@Nonnull UUID pageGroupId) {
		requireNonNull(pageGroupId);

		getDatabase().execute("""
				INSERT INTO page_group (page_group_id)
				VALUES (?)
				ON CONFLICT (page_group_id) DO NOTHING
				""", pageGroupId);
	}

	@Nonnull
	protected Configuration getConfiguration() {
		return configuration;
	}

	@Nonnull
	protected Strings getStrings() {
		return strings;
	}

	@Nonnull
	protected Logger getLogger() {
		return logger;
	}

	@Nonnull
	protected SystemService getSystemService() {
		return systemServiceProvider.get();
	}

	@Nonnull
	protected AccountService getAccountService() {
		return accountServiceProvider.get();
	}
}
