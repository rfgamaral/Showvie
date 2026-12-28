import { appendFileSync, readFileSync, writeFileSync } from "node:fs";

const HEADINGS = ["New", "Improved", "Fixed"];
const UNRELEASED = "## Unreleased\n";

const fail = (message) => {
  console.error(`::error::${message}`);
  process.exit(1);
};

const [release, notesFile] = process.argv.slice(2);
const changelog = readFileSync("CHANGELOG.md", "utf8");
const versions = readFileSync("versions.gradle", "utf8");

const section = changelog.split(/^(?=## )/m).find((it) => it.startsWith(UNRELEASED)) ?? UNRELEASED;
const notes = section.slice(UNRELEASED.length).trim();
const hasChanges = (text) => /^- /m.test(text);
if (!hasChanges(notes)) fail("CHANGELOG.md has no changes under Unreleased.");

const [intro, ...groups] = notes.split(/^### /m);
if (hasChanges(intro)) fail(`CHANGELOG.md has changes without a heading. Use ${HEADINGS.join(", ")}.`);

const headings = groups.map((it) => it.split("\n")[0].trim());
const unknown = headings.find((it) => !HEADINGS.includes(it));
if (unknown) fail(`CHANGELOG.md uses "${unknown}" as a heading. Use ${HEADINGS.join(", ")}.`);

const empty = headings.find((_, index) => !hasChanges(groups[index]));
if (empty) fail(`CHANGELOG.md has no changes under ${empty}.`);

const current = versions.match(/^def name = '(.*)'$/m)[1];
const [major, minor, patch] = current.split(".").map(Number);
const isReleased = changelog.includes(`\n## ${current} - `);

let version = current;
if (isReleased) {
  if (release === "Major") version = `${major + 1}.0.0`;
  else if (headings.includes("New")) version = `${major}.${minor + 1}.0`;
  else version = `${major}.${minor}.${patch + 1}`;
}

const date = new Date().toISOString().slice(0, 10);
writeFileSync("CHANGELOG.md", changelog.replace(UNRELEASED, `## ${version} - ${date}\n`));
writeFileSync("versions.gradle", versions.replace(`def name = '${current}'`, `def name = '${version}'`));
writeFileSync(notesFile, `${notes}\n`);
appendFileSync(process.env.GITHUB_ENV, `VERSION=${version}\nAPK=Showvie-${version}.apk\n`);
console.log(`Showvie ${version}\n\n${notes}`);
