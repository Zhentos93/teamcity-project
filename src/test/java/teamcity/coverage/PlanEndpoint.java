package teamcity.coverage;

public record PlanEndpoint(String caseId, String testClass, String priority,
                           String title, String method, String swaggerPath) {
    public boolean hasEndpoint() {
        return !method.isBlank();
    }
}
