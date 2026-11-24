package teamcity.api.steps;

import io.restassured.builder.RequestSpecBuilder;
import io.restassured.specification.RequestSpecification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import teamcity.api.models.*;
import teamcity.api.requests.requesters.ValidatedCrudRequester;
import teamcity.api.requests.requesters.ValidatedGetAllRequester;
import teamcity.api.requests.skeleton.Endpoint;
import teamcity.api.requests.skeleton.PathParam;
import teamcity.api.specs.ResponseSpecs;
import teamcity.api.storage.TestDataStorage;

import java.util.List;
import java.util.Map;

public class VcsRootSteps {
    public static final String GIT_VCS_NAME = "jetbrains.git";
    private static final String ANONYMOUS_GIT_AUTH = "ANONYMOUS";
    private static final Logger LOGGER = LoggerFactory.getLogger(VcsRootSteps.class);

    private final RequestSpecification userSpecification;

    public VcsRootSteps(RequestSpecification userSpecification) {
        this.userSpecification = userSpecification;
    }

    public VcsRootResponse createGitRoot(String projectId, String name, String repositoryUrl, String branch) {
        String rootId = projectId + "_GitRoot";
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
                                new Property(GitVcsPropertyName.AUTH_METHOD.getValue(), ANONYMOUS_GIT_AUTH)))
                        .build())
                .build();

        VcsRootResponse root = new ValidatedCrudRequester<VcsRootResponse>(
                withFields("id,name,vcsName,href"), Endpoint.VCS_ROOTS, ResponseSpecs.okJson())
                .post(request);

        TestDataStorage.registerDeletion("VCS root " + rootId, Endpoint.VCS_ROOT, Map.of(
                PathParam.VCS_ROOT_LOCATOR.getValue(), Locator.ID.of(rootId))
        );

        LOGGER.info("[VCS] Git VCS root created: name='{}', id='{}'", root.getName(), root.getId());
        return root;
    }

    public VcsRootResponse getById(String rootId) {
        LOGGER.info("[VCS] Getting VCS root by id: {}", rootId);
        return new ValidatedCrudRequester<VcsRootResponse>(
                withFields("id,project(id),properties(property(name,value))"), Endpoint.VCS_ROOT, ResponseSpecs.okJson())
                .get(Map.of(PathParam.VCS_ROOT_LOCATOR.getValue(), Locator.ID.of(rootId)));
    }

    public VcsRootEntry attachToBuildType(String buildTypeId, String rootId) {
        LOGGER.info("[VCS] Attaching VCS root '{}' to build configuration '{}'", rootId, buildTypeId);
        VcsRootEntry request = new VcsRootEntry("PRIMARY", new VcsRootEntry.VcsRootRef(rootId));

        VcsRootEntry entry = new ValidatedCrudRequester<VcsRootEntry>(
                withFields("id,vcs-root(id)"), Endpoint.BUILD_TYPE_VCS_ROOT_ENTRY, ResponseSpecs.okJson())
                .post(Map.of(PathParam.BT_LOCATOR.getValue(), Locator.ID.of(buildTypeId)), request);

        LOGGER.info("[VCS] VCS root attachment created: entryId='{}', buildTypeId='{}'", entry.getId(), buildTypeId);
        return entry;
    }

    public VcsRootEntriesResponse getBuildTypeVcsRoots(String buildTypeId) {
        LOGGER.info("[VCS] Getting VCS roots for build configuration: {}", buildTypeId);
        return new ValidatedGetAllRequester<VcsRootEntriesResponse>(
                withFields("vcs-root-entry(vcs-root(id))"), Endpoint.BUILD_TYPE_VCS_ROOT_ENTRIES, ResponseSpecs.okJson())
                .getAll(Map.of(PathParam.BT_LOCATOR.getValue(), Locator.ID.of(buildTypeId)));
    }

    private RequestSpecification withFields(String fields) {
        return new RequestSpecBuilder()
                .addRequestSpecification(userSpecification)
                .addQueryParam("fields", fields)
                .build();
    }
}
