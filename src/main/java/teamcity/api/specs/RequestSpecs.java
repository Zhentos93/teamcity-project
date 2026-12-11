package teamcity.api.specs;

import com.github.viclovsky.swagger.coverage.SwaggerCoverageRestAssured;
import io.qameta.allure.restassured.AllureRestAssured;
import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.config.LogConfig;
import io.restassured.filter.log.LogDetail;
import io.restassured.filter.log.RequestLoggingFilter;
import io.restassured.filter.log.ResponseLoggingFilter;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import teamcity.api.configs.Config;

import java.util.List;
import java.util.Set;


public final class RequestSpecs {
    public static final String AUTHORIZATION = "Authorization";

    private RequestSpecs() {
    }

    public static RequestSpecification systemAdminSpec() {
        return defaultBuilder()
                .setAuth(RestAssured.preemptive().basic(Config.adminUsername(), Config.adminPassword()))
                .build();
    }

    public static RequestSpecification basicAuth(String username, String password) {
        return defaultBuilder()
                .setAuth(RestAssured.preemptive().basic(username, password))
                .build();
    }

    private static RequestSpecBuilder defaultBuilder() {
        return new RequestSpecBuilder()
                .setBaseUri(Config.apiBaseUrl())
                .setContentType(ContentType.JSON)
                .setAccept(ContentType.JSON)
                .setConfig(RestAssured.config().logConfig(LogConfig.logConfig()
                        .blacklistDefaultSensitiveHeaders()
                        .blacklistHeader(RequestSpecs.AUTHORIZATION)))
                .addFilters(List.of(
                        new RequestLoggingFilter(
                                LogDetail.ALL, true, System.out, true,
                                Set.of(RequestSpecs.AUTHORIZATION)
                        ),
                        new ResponseLoggingFilter(),
                        new SwaggerCoverageRestAssured(),
                        new AllureRestAssured()
                ));
    }

    public static RequestSpecification unauthenticatedSpec() {
        return defaultBuilder()
                .build();
    }

    public static RequestSpecification tokenAuth(String token) {
        return defaultBuilder()
                .addHeader(AUTHORIZATION, "Bearer " + token)
                .build();
    }
}
