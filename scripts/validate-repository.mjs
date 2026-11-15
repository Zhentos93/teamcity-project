import { readdir, readFile } from "node:fs/promises";
import { dirname, extname, join, relative } from "node:path";
import { fileURLToPath } from "node:url";

const projectRoot = dirname(dirname(fileURLToPath(import.meta.url)));
const rootsToValidate = ["mcp", "swagger"];
const ignoredDirectories = new Set(["node_modules"]);
const errors = [];
const jsonFiles = [];

async function collectJsonFiles(directory) {
  const entries = await readdir(directory, { withFileTypes: true });

  for (const entry of entries) {
    if (entry.isDirectory() && ignoredDirectories.has(entry.name)) {
      continue;
    }

    const entryPath = join(directory, entry.name);

    if (entry.isDirectory()) {
      await collectJsonFiles(entryPath);
    } else if (entry.isFile() && extname(entry.name) === ".json") {
      jsonFiles.push(entryPath);
    }
  }
}

for (const root of rootsToValidate) {
  await collectJsonFiles(join(projectRoot, root));
}

for (const filePath of jsonFiles.sort()) {
  const projectPath = relative(projectRoot, filePath);

  try {
    const data = JSON.parse(await readFile(filePath, "utf8"));

    if (projectPath.endsWith("teamcity-local.postman_environment.json")) {
      const secretKeys = new Set([
        "systemAdminToken",
        "clientToken",
        "viewerToken"
      ]);

      for (const item of data.values ?? []) {
        if (secretKeys.has(item.key) && item.value) {
          errors.push(`${projectPath}: secret placeholder ${item.key} is not empty`);
        }
      }
    }
  } catch (error) {
    const message = error instanceof Error ? error.message : String(error);
    errors.push(`${projectPath}: ${message}`);
  }
}

if (errors.length > 0) {
  console.error(errors.join("\n"));
  process.exitCode = 1;
} else {
  console.log(`Validated ${jsonFiles.length} JSON files.`);
}
