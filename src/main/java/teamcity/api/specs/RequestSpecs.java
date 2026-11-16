package teamcity.api.specs;

import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.config.LogConfig;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import teamcity.api.configs.Config;

public final class RequestSpecs {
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
                .setConfig(RestAssured.config().logConfig(
                        LogConfig.logConfig()
                                .blacklistDefaultSensitiveHeaders()
                                .blacklistHeader("Authorization")));
    }
}
