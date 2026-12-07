package teamcity.coverage;

public record EndpointKey(String method, String path) {

    public static EndpointKey of(String method, String rawPath) {

        String path = rawPath.replaceAll("\\{[^}]+}", "{}");
        return new EndpointKey(method.toUpperCase(), path);
    }
}
