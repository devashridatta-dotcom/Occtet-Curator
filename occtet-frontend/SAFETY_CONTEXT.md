# Safety Context proof of concept

The frontend accepts one explicitly supplied assessment through
`SafetyContextImportService.importJson`. It validates the JSON, resolves exactly
one accessible SoftwareComponent by PURL, and persists the assessment through
Jmix repositories and DataManager under the caller's access constraints.
Existing assessments are preserved. An ambiguous PURL is rejected rather than
attaching an assessment to an arbitrary component. Updates require an existing
context ID and replace all assessment fields, including optional fields.

Example input:

```json
{
  "purl": "pkg:maven/org.slf4j/slf4j-api@2.0.13",
  "safetyRelevant": true,
  "assuranceLevel": "DAL-A",
  "rationale": "Assessment supplied by the component owner",
  "source": "manual review",
  "sourceDocument": "assessment.json"
}
```

`purl` and `safetyRelevant` are required. `safetyCategory`, `assuranceLevel`,
and `source` have a 255-character limit matching the database columns.
Assurance levels and categories are supplied assessment metadata; this code
does not certify or infer a component's safety suitability.

## Processing boundary

This proof of concept does not scan components or collect assessments in a
frontend loop. Automated collection, extraction, or bulk processing should use
a separate worker based on `occtet-nats/occtet-nats-template`, registered through
the existing microservice descriptor and deployment conventions. Such a worker
can scale independently of the frontend. Its task contract, organization scope,
retry/idempotency behavior, and assessment source still need to be agreed before
adding an automated workflow. The current frontend service only supports the
single-assessment persistence needed by the importer.

## Verification

Use JDK 21, Maven, and a supported Node.js installation that includes both npm
and npx (verified with Node 22.14.0 and pnpm 9.15.9). Build the frontend's
snapshot dependencies from the repository root first:

```powershell
mvn -f occtet-nats/pom.xml -pl occtet-common,occtet-ort-client -am install
```

Then run from `occtet-frontend`:

```powershell
.\gradlew.bat test --tests '*SafetyContext*'
```

For Java-only unit tests, the UI bundle tasks can be omitted:

```powershell
.\gradlew.bat test --tests '*SafetyContext*' -x vaadinPrepareFrontend -x vaadinBuildFrontend
```

The GitHub Maven repository is scoped to `eu.occtet.boc`; public dependencies
resolve through the public repositories without GitHub credentials. Local
snapshot builds must use the same Maven local repository as Gradle's
`mavenLocal()` (or pass the same `-Dmaven.repo.local=...` to both tools).

Frontend startup also requires the project's configured database and supporting
services. Passing unit tests alone does not verify application startup.
