package teamcity.api.specs;

import io.restassured.builder.ResponseSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.specification.ResponseSpecification;

import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.is;

public final class ResponseSpecs {
    private ResponseSpecs() {
    }

    public static ResponseSpecification okJson() {
        return new ResponseSpecBuilder()
                .expectStatusCode(200)
                .expectContentType(ContentType.JSON)
                .build();
    }

    public static ResponseSpecification noContent() {
        return new ResponseSpecBuilder()
                .expectStatusCode(204)
                .build();
    }

    public static ResponseSpecification notFound() {
        return new ResponseSpecBuilder()
                .expectStatusCode(404)
                .build();
    }

    /**
     * Успешное выполнение запроса (200) или ресурс не найден (404).
     */
    public static ResponseSpecification okOrNotFound() {
        return new ResponseSpecBuilder()
                .expectStatusCode(anyOf(is(200), is(404)))
                .build();
    }

    /**
     * Для очистки: удалено (200/204) или уже не существует (404).
     */
    public static ResponseSpecification deletedOrNotFound() {
        return new ResponseSpecBuilder()
                .expectStatusCode(anyOf(is(200), is(204), is(404)))
                .build();
    }

    public static ResponseSpecification ok() {
        return new ResponseSpecBuilder()
                .expectStatusCode(200)
                .build();
    }

    public static ResponseSpecification forbidden() {
        return new ResponseSpecBuilder()
                .expectStatusCode(403)
                .build();
    }

    public static ResponseSpecification badRequest() {
        return new ResponseSpecBuilder()
                .expectStatusCode(400)
                .build();
    }

    public static ResponseSpecification unauthorized() {
        return new ResponseSpecBuilder()
                .expectStatusCode(401)
                .build();
    }
}
