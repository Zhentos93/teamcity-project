package teamcity.api.requests.steps;

import common.storage.TestDataStorage;
import io.qameta.allure.Allure;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.specification.RequestSpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.models.*;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.requests.skeleton.PathParam;
import teamcity.api.requests.skeleton.QueryParam;
import teamcity.api.requests.skeleton.requesters.ValidatedCrudRequester;
import teamcity.api.requests.skeleton.requesters.ValidatedGetAllRequester;
import teamcity.api.specs.ResponseSpecs;

import java.util.List;
import java.util.UUID;

public class VcsRootSteps {
    public static final String GIT_VCS_NAME = "jetbrains.git";
    private static final String ANONYMOUS_GIT_AUTH = "ANONYMOUS";
    private static final String ROOT_ID_PREFIX = "_GitRoot_";
    private static final String PRIMARY_ENTRY_ID = "PRIMARY";
    private static final String CREATED_ROOT_FIELDS = "id,name,vcsName,href";
    private static final String ROOT_DETAILS_FIELDS = "id,project(id),properties(property(name,value))";
    private static final String ATTACHMENT_FIELDS = "id,vcs-root(id)";
    private static final String ATTACHED_ROOTS_FIELDS = "vcs-root-entry(vcs-root(id))";
    private static final Logger LOGGER = LoggerFactory.getLogger(VcsRootSteps.class);

    private final RequestSpecification userSpecification;

    public VcsRootSteps(RequestSpecification userSpecification) {
        this.userSpecification = userSpecification;
    }

    public VcsRootResponse createGitRoot(String projectId, String name, String repositoryUrl, String branch) {
        return Allure.step("Создать Git VCS root " + name + " в проекте " + projectId, () -> {
            String rootId = projectId + ROOT_ID_PREFIX + UUID.randomUUID()
                    .toString()
                    .replace("-", "");
            LOGGER.info("[VCS] Creating Git VCS root: id='{}', projectId='{}', branch='{}'", rootId, projectId, branch);

            CreateVcsRootRequest request = CreateVcsRootRequest.builder()
                    .id(rootId)
                    .name(name)
                    .vcsName(GIT_VCS_NAME)
                    .project(new ProjectRef(projectId))
                    .properties(PropertiesDto.builder()
                            .property(List.of(
                                    new Property(GitVcsPropertyName.URL.getValue(), repositoryUrl),
                                    new Property(GitVcsPropertyName.BRANCH.getValue(), branch),
                                    new Property(GitVcsPropertyName.AUTH_METHOD.getValue(), ANONYMOUS_GIT_AUTH)
                            ))
                            .build())
                    .build();

            VcsRootResponse root = new ValidatedCrudRequester<VcsRootResponse>(
                    withFields(CREATED_ROOT_FIELDS), Endpoint.VCS_ROOTS, ResponseSpecs.okJson())
                    .post(request);

            TestDataStorage.registerDeletion(
                    "VCS root " + rootId, Endpoint.VCS_ROOT, PathParam.VCS_ROOT_LOCATOR.of(Locator.ID.of(rootId))
            );

            LOGGER.info("[VCS] Git VCS root created: name='{}', id='{}'", root.getName(), root.getId());
            return root;
        });
    }

    public VcsRootResponse getById(String rootId) {
        return Allure.step("Получить VCS root " + rootId, () -> {
            LOGGER.info("[VCS] Getting VCS root by id: {}", rootId);
            return new ValidatedCrudRequester<VcsRootResponse>(
                    withFields(ROOT_DETAILS_FIELDS), Endpoint.VCS_ROOT, ResponseSpecs.okJson())
                    .get(PathParam.VCS_ROOT_LOCATOR.of(Locator.ID.of(rootId)));
        });
    }

    public VcsRootEntry attachToBuildType(String buildTypeId, String rootId) {
        return Allure.step("Привязать VCS root " + rootId + " к конфигурации " + buildTypeId, () -> {
            LOGGER.info("[VCS] Attaching VCS root '{}' to build configuration '{}'", rootId, buildTypeId);
            VcsRootEntry request = new VcsRootEntry(PRIMARY_ENTRY_ID, new VcsRootEntry.VcsRootRef(rootId));

            VcsRootEntry entry = new ValidatedCrudRequester<VcsRootEntry>(
                    withFields(ATTACHMENT_FIELDS), Endpoint.BUILD_TYPE_VCS_ROOT_ENTRY, ResponseSpecs.okJson())
                    .post(PathParam.BT_LOCATOR.of(Locator.ID.of(buildTypeId)), request);

            LOGGER.info("[VCS] VCS root attachment created: entryId='{}', buildTypeId='{}'", entry.getId(), buildTypeId);
            return entry;
        });
    }

    public VcsRootEntriesResponse getBuildTypeVcsRoots(String buildTypeId) {
        return Allure.step("Получить VCS roots конфигурации сборки " + buildTypeId, () -> {
            LOGGER.info("[VCS] Getting VCS roots for build configuration: {}", buildTypeId);
            return new ValidatedGetAllRequester<VcsRootEntriesResponse>(
                    withFields(ATTACHED_ROOTS_FIELDS), Endpoint.BUILD_TYPE_VCS_ROOT_ENTRIES, ResponseSpecs.okJson())
                    .getAll(PathParam.BT_LOCATOR.of(Locator.ID.of(buildTypeId)));
        });
    }

    private RequestSpecification withFields(String fields) {
        return new RequestSpecBuilder()
                .addRequestSpecification(userSpecification)
                .addQueryParam(QueryParam.FIELDS.getValue(), fields)
                .build();
    }
}
