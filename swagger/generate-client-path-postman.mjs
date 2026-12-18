import {createHash} from "node:crypto";
import {mkdir, readFile, writeFile} from "node:fs/promises";
import {dirname, join} from "node:path";
import {fileURLToPath} from "node:url";

const scriptDir = dirname(fileURLToPath(import.meta.url));
const sourcePath = join(scriptDir, "swagger.json");
const outputDir = join(scriptDir, "client-path");
const postmanDir = join(outputDir, "postman");
const STEP_PARAMETER_PATH = "/app/rest/buildTypes/{btLocator}/steps/{stepId}/parameters/{parameterName}";
const BUILD_TYPE_SETTING_PATH = "/app/rest/buildTypes/{btLocator}/settings/{field}";

const source = JSON.parse(await readFile(sourcePath, "utf8"));

const ACTORS = {
    ADMIN: {
        id: "ADMIN",
        label: "System Administrator",
        tokenPlaceholder: "{{systemAdminToken}}"
    },
    CLIENT: {
        id: "CLIENT",
        label: "Client (обычный пользователь с правами Project Administrator в тестовом проекте)",
        tokenPlaceholder: "{{clientToken}}"
    },
    VIEWER: {
        id: "VIEWER",
        label: "Project Viewer",
        tokenPlaceholder: "{{viewerToken}}"
    },
    NONE: {
        id: "NO_AUTH",
        label: "Без авторизации",
        tokenPlaceholder: ""
    }
};

const RUSSIAN_SUMMARIES = {
    getAllProjects: "Получение списка проектов",
    addProject: "Создание нового проекта",
    getProject: "Получение проекта по locator",
    deleteProject: "Удаление проекта по locator",
    addVcsRoot: "Создание нового VCS root",
    getRootEndpoints: "Получение VCS root по locator",
    deleteVcsRoot: "Удаление VCS root по locator",
    addBuildType: "Создание build configuration в указанном проекте",
    getBuildType: "Получение build configuration по locator",
    deleteBuildType: "Удаление build configuration по locator",
    getAllBuildSteps: "Получение всех build steps",
    addBuildStepToBuildType: "Добавление build step",
    addParameterToBuildStep: "Изменение параметра build step",
    setBuildTypeSetting: "Изменение настройки build configuration",
    getAllVcsRootsOfBuildType: "Получение подключённых VCS roots",
    addVcsRootToBuildType: "Подключение VCS root к build configuration",
    getAllTriggers: "Получение всех triggers",
    addTriggerToBuildType: "Добавление trigger в build configuration",
    getAllAgentRequirements: "Получение требований build configuration к агенту",
    addBuildToQueue: "Добавление build в очередь",
    getQueuedBuild: "Получение build из очереди по locator",
    cancelQueuedBuild: "Отмена build в очереди",
    getCompatibleAgentsForBuild: "Получение совместимых агентов для build в очереди",
    getBuild: "Получение build по locator",
    getBuildProblems: "Получение проблем build",
    getBuildTestOccurrences: "Получение результатов тестов build",
    getFilesListOfBuild: "Получение списка артефактов build",
    downloadFileOfBuild: "Скачивание указанного артефакта build",
    getAllAgents: "Получение списка известных агентов",
    getAgent: "Получение агента по locator",
    getAuthorizedInfo: "Получение статуса авторизации агента",
    setAuthorizedInfo: "Изменение статуса авторизации агента",
    getEnabledInfo: "Получение статуса enabled агента",
    setEnabledInfo: "Изменение статуса enabled агента",
    getCompatibleBuildTypes: "Получение совместимых с агентом build configurations",
    getIncompatibleBuildTypes: "Получение несовместимых с агентом build configurations",
    getAllUsers: "Получение списка пользователей",
    addUser: "Создание нового пользователя",
    getUser: "Получение пользователя по locator",
    deleteUser: "Удаление пользователя по locator",
    getRoles: "Получение списка ролей",
    addRoleToUserAtScope: "Назначение пользователю роли в указанном scope",
    removeUserRoleAtScope: "Снятие с пользователя роли в указанном scope",
    getUserPermissions: "Получение эффективных прав пользователя",
    getApiVersion: "Получение версии REST API",
    getServerInfo: "Получение информации о сервере",
    getHealthItems: "Получение состояния сервера"
};

function bilingualSummary(operation) {
    const english = (operation.summary || "Get server health").trim().replace(/[.\s]+$/, "");
    const russian = RUSSIAN_SUMMARIES[operation.operationId];
    if (!russian) throw new Error(`Russian summary is missing for operationId: ${operation.operationId}`);
    return `${english}. / ${russian}.`;
}

const collections = [
    {
        file: "01-projects-vcs.postman_collection.json",
        name: "TeamCity 01 — Projects and VCS",
        description: "Создание проекта и подключение существующего Git-репозитория.",
        defaultActor: ACTORS.CLIENT,
        requests: [
            request("GET", "/app/rest/projects", "Получить список проектов", undefined, undefined, {
                actor: ACTORS.VIEWER
            }),
            request("POST", "/app/rest/projects", "Создать проект", {
                name: "{{projectName}}"
            }),
            request("GET", "/app/rest/projects/{projectLocator}", "Получить проект", undefined, undefined, {
                actor: ACTORS.VIEWER
            }),
            request("DELETE", "/app/rest/projects/{projectLocator}", "Удалить проект", undefined, undefined, {
                priority: "CLEANUP"
            }),
            request("POST", "/app/rest/vcs-roots", "Создать Git VCS root", {
                name: "{{vcsRootName}}",
                vcsName: "jetbrains.git",
                project: {locator: "id:TcEvaluationProject"},
                properties: {
                    property: [
                        {name: "url", value: "{{gitRepositoryUrl}}"}
                    ]
                }
            }),
            request("GET", "/app/rest/vcs-roots/{vcsRootLocator}", "Получить VCS root"),
            request("DELETE", "/app/rest/vcs-roots/{vcsRootLocator}", "Удалить VCS root", undefined, undefined, {
                priority: "CLEANUP"
            })
        ]
    },
    {
        file: "02-build-configuration.postman_collection.json",
        name: "TeamCity 02 — Build Configuration",
        description: "Настройка Maven build configuration, VCS root и VCS trigger.",
        defaultActor: ACTORS.CLIENT,
        requests: [
            request("POST", "/app/rest/projects/{projectLocator}/buildTypes", "Создать build configuration", {
                name: "{{buildTypeName}}"
            }),
            request("GET", "/app/rest/buildTypes/{btLocator}", "Получить build configuration"),
            request("DELETE", "/app/rest/buildTypes/{btLocator}", "Удалить build configuration", undefined, undefined, {
                priority: "CLEANUP"
            }),
            request("GET", "/app/rest/buildTypes/{btLocator}/steps", "Получить build steps"),
            request("POST", "/app/rest/buildTypes/{btLocator}/steps", "Добавить Maven step", {
                type: "Maven2",
                properties: {
                    property: [
                        {name: "goals", value: "clean test"}
                    ]
                }
            }),
            request("PUT", STEP_PARAMETER_PATH, "Изменить цели Maven step", "clean package", undefined, {
                contentType: "text/plain",
                responseType: "text/plain"
            }),
            request("PUT", BUILD_TYPE_SETTING_PATH, "Настроить публикацию JAR", "target/fixture.jar", undefined, {
                contentType: "text/plain",
                responseType: "text/plain"
            }),
            request("GET", "/app/rest/buildTypes/{btLocator}/vcs-root-entries", "Получить подключённые VCS roots"),
            request("POST", "/app/rest/buildTypes/{btLocator}/vcs-root-entries", "Подключить VCS root", {
                id: "PRIMARY",
                "vcs-root": {locator: "id:TcEvaluationProject_EvaluationGit"}
            }),
            request("GET", "/app/rest/buildTypes/{btLocator}/triggers", "Получить triggers"),
            request("POST", "/app/rest/buildTypes/{btLocator}/triggers", "Добавить VCS trigger", {
                type: "vcsTrigger"
            }, undefined, {priority: "P1"}),
            request("GET", "/app/rest/buildTypes/{btLocator}/agent-requirements", "Получить требования к агенту")
        ]
    },
    {
        file: "03-builds-results.postman_collection.json",
        name: "TeamCity 03 — Builds and Results",
        description: "Запуск сборки, очередь, диагностика, тесты и артефакты.",
        defaultActor: ACTORS.CLIENT,
        requests: [
            request("POST", "/app/rest/buildQueue", "Запустить build", {
                buildType: {locator: "id:TcEvaluationProject_MavenBuild"}
            }),
            request("GET", "/app/rest/buildQueue/{queuedBuildLocator}", "Получить build из очереди"),
            request("GET", "/app/rest/buildQueue/{queuedBuildLocator}/compatibleAgents", "Получить совместимые агенты"),
            request("POST", "/app/rest/buildQueue/{queuedBuildLocator}", "Отменить build в очереди", undefined, undefined, {
                priority: "P1"
            }),
            request("GET", "/app/rest/builds/{buildLocator}", "Получить результат build", undefined, undefined, {
                actor: ACTORS.VIEWER
            }),
            request("GET", "/app/rest/builds/{buildLocator}/problemOccurrences", "Получить ошибки build", undefined, undefined, {
                actor: ACTORS.VIEWER,
                priority: "P1"
            }),
            request("GET", "/app/rest/builds/{buildLocator}/testOccurrences", "Получить результаты тестов", undefined, undefined, {
                actor: ACTORS.VIEWER
            }),
            request("GET", "/app/rest/builds/{buildLocator}/artifacts", "Получить список артефактов", undefined, undefined, {
                actor: ACTORS.VIEWER,
                priority: "P1"
            }),
            request("GET", "/app/rest/builds/{buildLocator}/artifacts/files{path}", "Скачать артефакт", undefined, undefined, {
                actor: ACTORS.VIEWER,
                priority: "P1"
            })
        ]
    },
    {
        file: "04-agents.postman_collection.json",
        name: "TeamCity 04 — Agents",
        description: "Готовность, авторизация, включение и совместимость build agent.",
        defaultActor: ACTORS.CLIENT,
        requests: [
            request("GET", "/app/rest/agents", "Получить список агентов"),
            request("GET", "/app/rest/agents/{agentLocator}", "Получить агента"),
            request("GET", "/app/rest/agents/{agentLocator}/authorizedInfo", "Получить статус авторизации"),
            request("PUT", "/app/rest/agents/{agentLocator}/authorizedInfo", "Авторизовать агента", {
                status: true
            }, undefined, {actor: ACTORS.ADMIN, priority: "SETUP"}),
            request("GET", "/app/rest/agents/{agentLocator}/enabledInfo", "Получить статус enabled"),
            request("PUT", "/app/rest/agents/{agentLocator}/enabledInfo", "Включить агента", {
                status: true
            }, undefined, {actor: ACTORS.ADMIN, priority: "SETUP"}),
            request("GET", "/app/rest/agents/{agentLocator}/compatibleBuildTypes", "Получить совместимые build configurations"),
            request("GET", "/app/rest/agents/{agentLocator}/incompatibleBuildTypes", "Получить несовместимые build configurations", undefined, undefined, {
                priority: "P1"
            })
        ]
    },
    {
        file: "05-users-roles.postman_collection.json",
        name: "TeamCity 05 — Users and Roles",
        description: "Служебная подготовка пользователей и ролей. Не является основным клиентским путём.",
        defaultActor: ACTORS.ADMIN,
        defaultPriority: "SETUP",
        requests: [
            request("GET", "/app/rest/users", "Получить список пользователей"),
            request("POST", "/app/rest/users", "Создать пользователя", {
                username: "{{username}}"
            }),
            request("GET", "/app/rest/users/{userLocator}", "Получить пользователя"),
            request("DELETE", "/app/rest/users/{userLocator}", "Удалить пользователя"),
            request("GET", "/app/rest/roles", "Получить список ролей"),
            request("PUT", "/app/rest/users/{userLocator}/roles/{roleId}/{scope}", "Назначить роль пользователю"),
            request("DELETE", "/app/rest/users/{userLocator}/roles/{roleId}/{scope}", "Снять роль с пользователя"),
            request("GET", "/app/rest/users/{userLocator}/permissions", "Получить права пользователя")
        ]
    },
    {
        file: "06-server-health.postman_collection.json",
        name: "TeamCity 06 — Server Health",
        description: "Версия API, информация о сервере и его состояние.",
        defaultActor: ACTORS.VIEWER,
        defaultPriority: "SETUP",
        requests: [
            request("GET", "/app/rest/apiVersion", "Получить версию REST API"),
            request("GET", "/app/rest/server", "Получить информацию о сервере"),
            request("GET", "/app/rest/health", "Получить состояние сервера")
        ]
    },
    {
        file: "07-access-control.postman_collection.json",
        name: "TeamCity 07 — Access Control",
        description: "Минимальный набор репрезентативных проверок авторизации и прав. Не дублирует всю функциональную регрессию для каждой роли.",
        defaultActor: ACTORS.VIEWER,
        defaultPriority: "P0",
        requests: [
            request("GET", "/app/rest/projects/{projectLocator}", "Viewer может получить проект", undefined, undefined, {
                actor: ACTORS.VIEWER,
                expectedStatus: 200
            }),
            request("POST", "/app/rest/projects", "Viewer не может создать проект", {
                name: "{{forbiddenProjectName}}"
            }, undefined, {
                actor: ACTORS.VIEWER,
                expectedStatus: 403
            }),
            request("DELETE", "/app/rest/projects/{projectLocator}", "Viewer не может удалить проект", undefined, undefined, {
                actor: ACTORS.VIEWER,
                expectedStatus: 403
            }),
            request("POST", "/app/rest/users", "Client не может создать пользователя", {
                username: "{{forbiddenUsername}}"
            }, undefined, {
                actor: ACTORS.CLIENT,
                expectedStatus: 403
            }),
            request("GET", "/app/rest/agents", "Viewer не может просматривать детали агентов", undefined, undefined, {
                actor: ACTORS.VIEWER,
                expectedStatus: 403
            }),
            request("GET", "/app/rest/server", "Запрос без токена отклонён", undefined, undefined, {
                actor: ACTORS.NONE,
                expectedStatus: 401
            })
        ]
    }
];

function request(method, path, name, body, testScript, options = {}) {
    return {method, path, name, body, testScript, ...options};
}

function postmanPath(path) {
    return path;
}

const PATH_PARAMETER_EXAMPLES = {
    projectLocator: "id:TcEvaluationProject",
    vcsRootLocator: "id:TcEvaluationProject_EvaluationGit",
    btLocator: "id:TcEvaluationProject_MavenBuild",
    stepId: "RUNNER_1",
    parameterName: "goals",
    field: "artifactRules",
    queuedBuildLocator: "id:100",
    buildLocator: "id:100",
    agentLocator: "id:1",
    userLocator: "username:tc_evaluation_user",
    roleId: "PROJECT_ADMIN",
    scope: "p:TcEvaluationProject",
    path: "/artifact.txt"
};

function pathParameterInstructions(path) {
    const names = [...path.matchAll(/\{([^{}]+)\}/g)].map((match) => match[1]);
    if (!names.length) return undefined;
    return [
        "Перед отправкой замените Swagger path placeholders вручную:",
        ...names.map((name) => `- {${name}} → ${PATH_PARAMETER_EXAMPLES[name] || "нужное значение"}`)
    ].join("\n");
}

function stableId(value) {
    const hex = createHash("sha256").update(value).digest("hex").slice(0, 32);
    return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-4${hex.slice(13, 16)}-a${hex.slice(17, 20)}-${hex.slice(20, 32)}`;
}

function sharedVariables() {
    return [
        ["projectName", "TC Evaluation Project"],
        ["vcsRootName", "Evaluation Git"],
        ["buildTypeName", "Maven Build"],
        ["username", "tc_evaluation_user"],
        ["forbiddenProjectName", "Must Not Be Created"],
        ["forbiddenUsername", "must_not_be_created"]
    ];
}

function authDescription(actor) {
    if (actor.id === ACTORS.NONE.id) return "Авторизация: отсутствует намеренно.";
    return `Authorization: Bearer ${actor.tokenPlaceholder} — значение берётся из выбранного Postman-окружения.`;
}

function requestAuth(actor) {
    if (actor.id === ACTORS.NONE.id) return {type: "noauth"};
    return {
        type: "bearer",
        bearer: [{key: "token", value: actor.tokenPlaceholder, type: "string"}]
    };
}

function isBinaryResponse(entry) {
    return entry.path.endsWith("/artifacts/files{path}");
}

function isPlainTextResponse(entry) {
    return entry.path === "/app/rest/apiVersion";
}

function expectedStatus(entry) {
    if (entry.expectedStatus !== undefined) return entry.expectedStatus;
    return entry.method === "DELETE" ? 204 : 200;
}

function responseAssertions(entry, status) {
    const lines = [
        `pm.test(${JSON.stringify(`HTTP ${status}`)}, function () {`,
        `  pm.response.to.have.status(${status});`,
        "});"
    ];

    if (status !== 200) return lines;

    if (entry.responseType === "text/plain") {
        lines.push(
            "pm.test(\"Content-Type — text/plain\", function () {",
            "  pm.expect(pm.response.headers.get(\"Content-Type\") || \"\").to.include(\"text/plain\");",
            "});",
            "pm.test(\"Сохранённое значение совпадает с отправленным\", function () {",
            "  pm.expect(pm.response.text()).to.eql(pm.variables.replaceIn(pm.request.body.raw));",
            "});"
        );
        return lines;
    }

    if (isBinaryResponse(entry)) {
        lines.push(
            "pm.test(\"Артефакт не пустой\", function () {",
            "  pm.expect(pm.response.stream.byteLength).to.be.above(0);",
            "});"
        );
        return lines;
    }

    if (isPlainTextResponse(entry)) {
        lines.push(
            "pm.test(\"Ответ содержит версию REST API\", function () {",
            "  pm.expect(pm.response.text().trim()).to.not.equal(\"\");",
            "});"
        );
        return lines;
    }

    const example = compactResponse(entry);
    const requiredKeys = example && typeof example === "object" && !Array.isArray(example)
        ? Object.keys(example)
        : [];

    lines.push(
        "pm.test(\"Content-Type — JSON\", function () {",
        "  pm.expect(pm.response.headers.get(\"Content-Type\") || \"\").to.include(\"application/json\");",
        "});",
        "const responseJson = pm.response.json();"
    );

    if (requiredKeys.length) {
        lines.push(
            "pm.test(\"Обязательные поля ответа присутствуют\", function () {",
            `  pm.expect(responseJson).to.include.all.keys(${JSON.stringify(requiredKeys)});`,
            "});"
        );
    }

    if (entry.path === "/app/rest/projects" && entry.method === "POST") {
        lines.push(
            "pm.test(\"Создан проект с ожидаемым именем\", function () {",
            "  pm.expect(responseJson.name).to.eql(pm.environment.get(\"projectName\"));",
            "});"
        );
    }

    if (entry.path === "/app/rest/agents/{agentLocator}" && entry.method === "GET") {
        lines.push(
            "pm.test(\"Агент возвращает признаки готовности\", function () {",
            "  pm.expect(responseJson).to.include.all.keys(\"connected\", \"authorized\", \"enabled\");",
            "});"
        );
    }

    if (entry.testScript?.length) lines.push(...entry.testScript);
    return lines;
}

function toPostmanCollection(spec) {
    const bodyDescription = spec.requests.some((entry) => entry.contentType === "text/plain")
        ? "В запросах с body используется raw JSON с обязательными для сценария полями или raw Text для параметров шага и настроек конфигурации."
        : "В запросах с body используется raw JSON только с обязательными для сценария полями.";
    return {
        info: {
            _postman_id: stableId(spec.name),
            name: spec.name,
            description: `${spec.description}\n\nИсточник: TeamCity REST API ${source.info.version}. ${bodyDescription} Каждый запрос содержит явную Bearer-настройку с placeholder вместо секрета.`,
            schema: "https://schema.getpostman.com/json/collection/v2.1.0/collection.json"
        },
        event: [],
        item: spec.requests.map((entry) => {
            const operation = getOperation(entry);
            const actor = entry.actor || spec.defaultActor;
            const priority = entry.priority || spec.defaultPriority || "P0";
            const status = expectedStatus(entry);
            const pathInstructions = pathParameterInstructions(entry.path);
            const headers = [{key: "Accept", value: entry.responseType || "application/json", type: "text"}];
            if (entry.body !== undefined) {
                headers.push({key: "Content-Type", value: entry.contentType || "application/json", type: "text"});
            }
            const item = {
                name: `[${priority}][${actor.id}] ${entry.name}`,
                protocolProfileBehavior: {
                    disableCookies: true
                },
                request: {
                    auth: requestAuth(actor),
                    method: entry.method,
                    header: headers,
                    url: `{{baseUrl}}${postmanPath(entry.path)}`,
                    description: [
                        bilingualSummary(operation),
                        ...(pathInstructions ? ["", pathInstructions] : []),
                        "",
                        `Приоритет: ${priority}`,
                        `Актор: ${actor.label}`,
                        `Ожидаемый HTTP status: ${status}`,
                        authDescription(actor),
                        "",
                        `Swagger operationId: ${operation.operationId}`
                    ].join("\n")
                },
                response: []
            };
            if (entry.body !== undefined) {
                item.request.body = {
                    mode: "raw",
                    raw: entry.contentType === "text/plain" ? entry.body : JSON.stringify(entry.body, null, 2),
                    options: {raw: {language: entry.contentType === "text/plain" ? "text" : "json"}}
                };
            }
            item.event = [{
                listen: "test",
                script: {type: "text/javascript", exec: responseAssertions(entry, status)}
            }];
            return item;
        })
    };
}

function getOperation(entry) {
    if (entry.path === BUILD_TYPE_SETTING_PATH && entry.method === "PUT") {
        return buildTypeSettingOperation();
    }
    const operation = source.paths?.[entry.path]?.[entry.method.toLowerCase()];
    if (!operation) {
        throw new Error(`Swagger operation not found: ${entry.method} ${entry.path}`);
    }
    return operation;
}

function schemaFromExample(value) {
    if (Array.isArray(value)) {
        return {
            type: "array",
            items: value.length ? schemaFromExample(value[0]) : {type: "object"},
            example: value
        };
    }
    if (value !== null && typeof value === "object") {
        return {
            type: "object",
            required: Object.keys(value),
            properties: Object.fromEntries(
                Object.entries(value).map(([key, item]) => [key, schemaFromExample(item)])
            ),
            example: value
        };
    }
    if (typeof value === "boolean") return {type: "boolean", example: value};
    if (typeof value === "number") {
        return {type: Number.isInteger(value) ? "integer" : "number", example: value};
    }
    return {type: "string", example: value};
}

const examples = {
    project: {
        id: "TcEvaluationProject",
        name: "TC Evaluation Project",
        href: "/app/rest/projects/id:TcEvaluationProject"
    },
    vcsRoot: {
        id: "TcEvaluationProject_EvaluationGit",
        name: "Evaluation Git",
        vcsName: "jetbrains.git",
        href: "/app/rest/vcs-roots/id:TcEvaluationProject_EvaluationGit"
    },
    buildType: {
        id: "TcEvaluationProject_MavenBuild",
        name: "Maven Build",
        projectId: "TcEvaluationProject",
        href: "/app/rest/buildTypes/id:TcEvaluationProject_MavenBuild"
    },
    step: {id: "RUNNER_1", type: "Maven2"},
    trigger: {id: "TRIGGER_1", type: "vcsTrigger"},
    agent: {
        id: 1,
        name: "teamcity-agent",
        connected: true,
        authorized: true,
        enabled: true
    },
    user: {
        id: 1,
        username: "tc_evaluation_user",
        href: "/app/rest/users/username:tc_evaluation_user"
    },
    build: {
        id: 100,
        buildTypeId: "TcEvaluationProject_MavenBuild",
        state: "finished",
        status: "SUCCESS",
        statusText: "Success"
    }
};

function compactResponse(entry) {
    const key = `${entry.method} ${entry.path}`;
    const byKey = {
        "GET /app/rest/projects": {count: 1, project: [examples.project]},
        "POST /app/rest/projects": examples.project,
        "GET /app/rest/projects/{projectLocator}": examples.project,
        "POST /app/rest/vcs-roots": examples.vcsRoot,
        "GET /app/rest/vcs-roots/{vcsRootLocator}": examples.vcsRoot,
        "POST /app/rest/projects/{projectLocator}/buildTypes": examples.buildType,
        "GET /app/rest/buildTypes/{btLocator}": examples.buildType,
        "GET /app/rest/buildTypes/{btLocator}/steps": {count: 1, step: [examples.step]},
        "POST /app/rest/buildTypes/{btLocator}/steps": examples.step,
        "GET /app/rest/buildTypes/{btLocator}/vcs-root-entries": {
            count: 1,
            "vcs-root-entry": [{id: examples.vcsRoot.id}]
        },
        "POST /app/rest/buildTypes/{btLocator}/vcs-root-entries": {id: examples.vcsRoot.id},
        "GET /app/rest/buildTypes/{btLocator}/triggers": {count: 1, trigger: [examples.trigger]},
        "POST /app/rest/buildTypes/{btLocator}/triggers": examples.trigger,
        "GET /app/rest/buildTypes/{btLocator}/agent-requirements": {
            count: 1,
            "agent-requirement": [{id: "REQ_1", type: "exists"}]
        },
        "POST /app/rest/buildQueue": {...examples.build, state: "queued", status: "UNKNOWN"},
        "GET /app/rest/buildQueue/{queuedBuildLocator}": {
            ...examples.build,
            state: "queued",
            status: "UNKNOWN",
            waitReason: "Waiting for a compatible agent"
        },
        "GET /app/rest/buildQueue/{queuedBuildLocator}/compatibleAgents": {
            count: 1,
            agent: [examples.agent]
        },
        "POST /app/rest/buildQueue/{queuedBuildLocator}": {
            ...examples.build,
            state: "finished",
            status: "UNKNOWN",
            statusText: "Canceled"
        },
        "GET /app/rest/builds/{buildLocator}": examples.build,
        "GET /app/rest/builds/{buildLocator}/problemOccurrences": {
            count: 1,
            problemOccurrence: [{id: "problem:1", type: "TC_EXECUTION_TIMEOUT"}]
        },
        "GET /app/rest/builds/{buildLocator}/testOccurrences": {
            count: 1,
            testOccurrence: [{id: "test:1", name: "ExampleTest", status: "SUCCESS"}]
        },
        "GET /app/rest/builds/{buildLocator}/artifacts": {
            count: 1,
            file: [{name: "artifact.txt", size: 128, href: "/app/rest/builds/id:100/artifacts/files/artifact.txt"}]
        },
        "GET /app/rest/agents": {count: 1, agent: [examples.agent]},
        "GET /app/rest/agents/{agentLocator}": examples.agent,
        "GET /app/rest/agents/{agentLocator}/authorizedInfo": {status: true},
        "PUT /app/rest/agents/{agentLocator}/authorizedInfo": {status: true},
        "GET /app/rest/agents/{agentLocator}/enabledInfo": {status: true},
        "PUT /app/rest/agents/{agentLocator}/enabledInfo": {status: true},
        "GET /app/rest/agents/{agentLocator}/compatibleBuildTypes": {count: 1, buildType: [examples.buildType]},
        "GET /app/rest/agents/{agentLocator}/incompatibleBuildTypes": {count: 0, compatibility: []},
        "GET /app/rest/users": {count: 1, user: [examples.user]},
        "POST /app/rest/users": examples.user,
        "GET /app/rest/users/{userLocator}": examples.user,
        "GET /app/rest/roles": {
            count: 1,
            role: [{id: "PROJECT_DEVELOPER", name: "Project Developer"}]
        },
        "PUT /app/rest/users/{userLocator}/roles/{roleId}/{scope}": {
            roleId: "PROJECT_DEVELOPER",
            scope: "p:TcEvaluationProject"
        },
        "GET /app/rest/users/{userLocator}/permissions": {
            count: 1,
            permission: [{id: "RUN_BUILD"}]
        },
        "GET /app/rest/apiVersion": "2026.1",
        "GET /app/rest/server": {version: "2026.2.2", buildNumber: "239308"},
        "GET /app/rest/health": {count: 0, item: []}
    };
    return byKey[key];
}

function compactOperation(entry, operation) {
    const compact = structuredClone(operation);
    compact.summary = bilingualSummary(operation);
    compact.parameters = (compact.parameters || [])
        .filter((parameter) => parameter.required === true || (parameter.in === "body" && entry.body !== undefined))
        .map((parameter) => {
            if (parameter.in !== "body") return parameter;
            return {
                ...parameter,
                required: true,
                schema: schemaFromExample(entry.body),
                "x-example": entry.body
            };
        });
    if (!compact.parameters.length) delete compact.parameters;

    if (entry.method === "DELETE") {
        compact.responses = {"204": {description: "Операция выполнена успешно, тело ответа отсутствует."}};
        return compact;
    }

    if (entry.path.endsWith("/artifacts/files{path}")) {
        compact.produces = ["application/octet-stream"];
        compact.responses = {
            "200": {
                description: "Содержимое артефакта.",
                schema: {type: "string", format: "binary"}
            }
        };
        return compact;
    }

    const responseExample = compactResponse(entry) ?? {status: "OK"};
    compact.produces = ["application/json"];
    compact.responses = {
        "200": {
            description: "Успешный компактный ответ. Реальный набор полей зависит от операции и параметра fields.",
            schema: schemaFromExample(responseExample),
            examples: {"application/json": responseExample}
        }
    };
    return compact;
}

function buildFilteredSwagger() {
    const paths = {};
    const usedTags = new Set();

    for (const collection of collections) {
        for (const entry of collection.requests) {
            const method = entry.method.toLowerCase();
            const operation = getOperation(entry);
            paths[entry.path] ??= {};
            if (source.paths[entry.path]?.parameters) {
                paths[entry.path].parameters = source.paths[entry.path].parameters;
            }
            paths[entry.path][method] = compactOperation(entry, operation);
            for (const tag of operation.tags || []) usedTags.add(tag);
        }
    }

    const stepParameterOperation = structuredClone(source.paths[STEP_PARAMETER_PATH].put);
    stepParameterOperation.summary += " / Изменение параметра build step.";
    stepParameterOperation.description = "Для Maven-шагов parameterName=goals задаёт цели сборки, например clean package; parameterName=runnerArgs — аргументы Maven.";
    stepParameterOperation.externalDocs = {
        description: "TeamCity REST API: addParameterToBuildStep",
        url: "https://www.jetbrains.com/help/teamcity/rest/buildtypeapi.html#addParameterToBuildStep"
    };
    for (const parameter of stepParameterOperation.parameters) {
        if (parameter.in === "body") {
            parameter.required = true;
            parameter.schema.example = "clean package";
            parameter["x-example"] = "clean package";
        } else if (parameter.name === "parameterName") {
            parameter.description = "Имя параметра шага, например goals или runnerArgs.";
            parameter["x-example"] = "goals";
        }
    }
    stepParameterOperation.responses["200"].description = "Сохранённое значение параметра шага.";
    stepParameterOperation.responses["200"].examples = {"text/plain": "clean package"};
    paths[STEP_PARAMETER_PATH] = {put: stepParameterOperation};

    const settingOperation = buildTypeSettingOperation();
    settingOperation.summary = bilingualSummary(settingOperation);
    paths[BUILD_TYPE_SETTING_PATH] = {put: settingOperation};

    return {
        swagger: source.swagger,
        info: {
            ...source.info,
            title: "TeamCity REST API — Client Path Subset",
            description: "Клиентский путь стажировки: подмножество исходного Swagger и настройка artifactRules по документации JetBrains. Исходный swagger.json не изменён."
        },
        host: source.host,
        produces: ["application/json"],
        consumes: ["application/json"],
        tags: (source.tags || []).filter((tag) => usedTags.has(tag.name)),
        paths,
        definitions: {}
    };
}

function buildTypeSettingOperation() {
    return {
        tags: ["BuildType"],
        summary: "Update a build configuration setting.",
        description: "Для публикации JAR задайте field=artifactRules и передайте target/fixture.jar в теле запроса обычным текстом. Этот маршрут отсутствует в исходном swagger.json и добавлен по документации JetBrains.",
        operationId: "setBuildTypeSetting",
        consumes: ["text/plain"],
        produces: ["text/plain"],
        externalDocs: {
            description: "JetBrains: изменение Artifact paths через REST API",
            url: "https://support.jetbrains.com/hc/en-us/articles/40053611640722-Modifying-artifact-paths-of-build-configuration-using-REST-API"
        },
        parameters: [
            {name: "btLocator", in: "path", required: true, type: "string", format: "BuildTypeLocator"},
            {
                name: "field", in: "path", required: true, type: "string",
                description: "Имя настройки конфигурации. Для Artifact paths используется artifactRules.",
                "x-example": "artifactRules"
            },
            {
                name: "body", in: "body", required: true,
                schema: {type: "string", example: "target/fixture.jar"},
                "x-example": "target/fixture.jar"
            }
        ],
        responses: {
            "200": {
                description: "Сохранённое значение настройки конфигурации.",
                schema: {type: "string"},
                examples: {"text/plain": "target/fixture.jar"}
            }
        }
    };
}

function buildEnvironment() {
    return {
        id: stableId("TeamCity Local Environment"),
        name: "TeamCity Local",
        values: [
            {key: "baseUrl", value: "http://localhost:8111", enabled: true, type: "default"},
            {key: "systemAdminToken", value: "", enabled: true, type: "secret"},
            {key: "clientToken", value: "", enabled: true, type: "secret"},
            {key: "viewerToken", value: "", enabled: true, type: "secret"},
            {key: "gitRepositoryUrl", value: "", enabled: true, type: "default"},
            ...sharedVariables().map(([key, value]) => ({key, value, enabled: true, type: "default"}))
        ],
        _postman_variable_scope: "environment",
        _postman_exported_at: new Date(0).toISOString(),
        _postman_exported_using: "TeamCity client-path generator"
    };
}

await mkdir(postmanDir, {recursive: true});
await writeFile(
    join(outputDir, "teamcity-client-path.swagger.json"),
    `${JSON.stringify(buildFilteredSwagger(), null, 2)}\n`
);
await writeFile(
    join(postmanDir, "teamcity-local.postman_environment.json"),
    `${JSON.stringify(buildEnvironment(), null, 2)}\n`
);

for (const collection of collections) {
    await writeFile(
        join(postmanDir, collection.file),
        `${JSON.stringify(toPostmanCollection(collection), null, 2)}\n`
    );
}

const requestCount = collections.reduce((sum, item) => sum + item.requests.length, 0);
const uniqueOperationCount = new Set(
    collections.flatMap((collection) => collection.requests.map((entry) => `${entry.method} ${entry.path}`))
).size;

console.log(`Generated ${collections.length} Postman collections.`);
console.log(`Requests: ${requestCount}; unique TeamCity operations: ${uniqueOperationCount}.`);

