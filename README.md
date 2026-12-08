
# disa-returns-test-support-api

This service provides a **testing scaffold** for developers and ISA Managers integrating with the [DISA Returns API](https://github.com/hmrc/disa-returns).

It enables simulation of return submission and reconciliation scenarios that ISA Managers will encounter in production, allowing validation of integrations and error-handling logic before go-live.

It is available in development environments and external test. External test will be the sandbox integration environment for API consumers building applications.

## Available endpoints

### Generate reconciliation report

#### Endpoint summary

This endpoint enables simulation of the scenario where a user has successfully submitted and declared their return, and **NPS** makes a callback to the **DISA Returns API** to indicate the reconciliation report is ready for retrieval.

Note that in the case there are no reconciliation issues, NPS will not generate a report or make any callback. This scenario is not currently supported and this endpoint will generate a report for all valid inputs.

The API calls `POST /monthly/:zReference/reconciliation` on `disa-reporting-stubs` to generate and store the report,
then sends `POST /callback/monthly/:zReference` to `disa-returns`. A successful request returns `204 No Content`.
The report-ready notification links to `GET /monthly/:zReference/results` on `disa-returns`, which reads through
`disa-reporting`.

| Path | Method | Auth          | Purpose                                                               |
|---|---|---------------|-----------------------------------------------------------------------|
| `/monthly/:zReference/reconciliation` | **POST** | OAuth bearer token | Simulate NPS reconciliation report generation for a given Z-reference. |
| `/monthly/:zReference/reporting-window-override` | **PUT** | OAuth bearer token | Temporarily override the reporting window for the authenticated Z-reference. |


#### Path parameters

| Name | Type |   Example | Description | Constraints        |
|---|---|----------:|---|--------------------|
| `zReference` | `string` |   `Z1234` | ISA Manager reference for the return. | `Z` followed by 4 digits, or 4 to 8 digits when loose validation is enabled. |

#### Request body

All three counts are required non-negative integers:

```json
{
  "oversubscribed": 1,
  "traceAndMatch": 2,
  "failedEligibility": 3
}
```

#### Report issue limit

A single report can contain at most 2000 issues by default, counted across `oversubscribed`, `traceAndMatch` and
`failedEligibility`. If the total is over the limit, the endpoint returns `400 Bad Request` with the error code
`ISSUE_LIMIT_EXCEEDED`.

`disa-reporting-stubs` enforces the limit using its `monthly.report-issue-limit` setting. This service's `reportIssueLimit`
setting (default `2000`) is only used to build the error message.

### Override the reporting window

This endpoint overrides the simulated reporting window for a Z-reference in `disa-returns-stubs`. Each successful
request replaces the previous override for that reference.

```http
PUT /monthly/Z1234/reporting-window-override
Content-Type: application/json
Authorization: Bearer <access-token>
Accept: application/vnd.hmrc.1.0+json
```

```json
{
  "startDate": "2026-08-13T00:00:00Z",
  "endDate": "2026-08-31T23:59:59Z"
}
```

Both fields are required RFC3339 date-time values with a timezone. `startDate` must be before or equal to `endDate`,
and both boundaries are inclusive. To simulate an open window, use dates that contain the current instant.

A successful request returns `204 No Content`. By default, the override lasts for one hour from the most recent
successful request. The system clock is unchanged. When the override expires, the stub uses its default reporting window.

## Running the app

```bash
# Run the app locally with service manager
sm2 --start DISA_RETURNS_ALL
```

Use builds that include the reconciliation routes in `disa-reporting-stubs` and the Test Support API changes that
call them. For unpublished changes, run the affected checkouts with `sbt run`.

### Enrolment verification

When `features.enrolment-verification-enabled` is on, organisation requests need an active `HMRC-DISA-ORG` enrolment
whose `ZREF` matches the Z-reference in the request path. Agents follow the checks below. The flag defaults to `true`.
External Test and Staging disable it, so those environments require authentication without a matching DISA enrolment.

### Agent authentication

The `features.agent-authentication-enabled` flag controls whether agents can call the API on behalf of an ISA manager.
It defaults to `true` locally.

Agents must have an active `HMRC-AS-AGENT` enrolment.

How agent requests are handled depends on both flags:

| Enrolment verification | Agent authentication | Agent request outcome |
|---|---|---|
| `true` | `true` | Auth checks for a delegated `HMRC-DISA-ORG` enrolment for the Z-reference in the request path, using the `disa-auth` delegated auth rule. If the agent has one, the request is allowed. If not, it returns `403 Forbidden` with the error code `AGENT_CLIENT_RELATIONSHIP_NOT_FOUND`. |
| `true` | `false` | The request returns `401 Unauthorized`. |
| `false` | `true` or `false` | The request is allowed without checking the agent-client relationship. |

When enrolment verification is disabled, the agent authentication flag has no effect. Agents still need an active
`HMRC-AS-AGENT` enrolment.

### Z-reference validation

The `features.strict-z-reference-validation-enabled` flag controls the accepted Z-reference length. It defaults to
`true`, which accepts `Z` followed by exactly four digits. When disabled, loose validation accepts references containing
between four and eight digits. Validation is case-insensitive and valid references are normalized to uppercase.

### Performance tests

For Gatling performance tests, disable enrolment verification and strict Z-reference validation:

```bash
sbt -Dfeatures.enrolment-verification-enabled=false -Dfeatures.strict-z-reference-validation-enabled=false run
```

Leave enrolment verification enabled for the functional `disa-returns-api-tests` suite.

## Running the test suite

To run the unit tests:

```bash
sbt test
```

To run the integration tests:

```bash
sbt it/test
```

## Before you commit

Run `sbt precommit` to format Scala and sbt files, run the unit and integration tests, and generate a coverage report.

For formatting only:

```bash
# checks all source and sbt files are correctly formatted
sbt prePrChecks

# if checks fail, you can format with the following commands

# formats all source files
sbt scalafmtAll

# formats all sbt files
sbt scalafmtSbt

# formats just the main source files (excludes test and configuration files)
sbt scalafmt
```

## Viewing the API specifications

*For internal HMRC developers.*

This repository contains the OpenAPI definition for the ISA Returns Test Support API.

To view and test this documentation locally, follow the instructions below.

```zsh
# Run the API platform devhub preview locally with service manager
sm2 --start DEVHUB_PREVIEW_OPENAPI

# Run disa-returns-test-support-api locally
sbt run

# Open the API platform devhub preview in your browser
open http://localhost:9680/api-documentation/docs/openapi/preview/
```

From this page, you can enter the fully qualified url of the documentation you wish to view, for example:

```
http://localhost:1206/api/conf/1.0/application.yaml
```

### License

This code is open source software licensed under the [Apache 2.0 License]("http://www.apache.org/licenses/LICENSE-2.0.html").
