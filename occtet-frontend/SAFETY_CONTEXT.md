# Safety Context proof of concept

## Importing a JSON file

Open a saved Software Component, select the General Information tab, choose a
JSON file under Safety Context, and click **Import safety context**. The file
must contain one assessment object matching the component's saved PURL. Files
must be UTF-8 and no larger than 1 MiB. A sample is available in
`examples/safety-context.json`; replace its PURL with your component's PURL.

Successful imports are saved immediately and refresh the Safety Context list.
Closing the component view does not undo an imported assessment. Save any
component changes and reopen the view before importing. Malformed JSON and
PURL mismatches are rejected without creating an assessment. Re-importing a
valid file appends another assessment; this PoC does not deduplicate imports.

This uses the existing component-level PoC format. Product/baseline scoping and
the proposed versioned exchange schema remain future work. There is no REST
endpoint, automatic synchronization, or NATS import worker in this phase.

## Service behavior

The stand-alone `SafetyContextImportService.importJson` method validates one
explicitly supplied assessment and resolves exactly
one accessible SoftwareComponent by PURL, and persists the assessment through
Jmix repositories and DataManager under the caller's access constraints.
Existing assessments are preserved. An ambiguous PURL is rejected rather than
attaching an assessment to an arbitrary component. Updates require an existing
context ID and replace all assessment fields, including optional fields.

File imports instead use the explicitly selected saved component ID and verify
its stored PURL. Another component with the same PURL cannot redirect the import.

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
