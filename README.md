# Frontline Tickets API tests

An automated test suite for the Frontline Tickets claiming API. It runs on every push, stops the
pipeline when a test fails, and publishes a report the founder can read without a console log.

**Why it exists:** a change once went out untested, a buyer's repeated request issued two tickets,
and the founder refunded the duplicate by hand. This suite is there to catch that before a release.

| Look here first | |
|---|---|
| Latest report | https://edudzi-ama-nyaho.github.io/api-testing-frontline-tickets/ |
| Test plan, with all 45 test cases | [TESTPLAN.md](TESTPLAN.md) |
| Proof that a failing test stops the pipeline | [Run 31, red on purpose](https://github.com/Edudzi-Ama-Nyaho/api-testing-frontline-tickets/actions/runs/51447699553) |
| Proof that the key tests catch real bugs | [evidence/](evidence/README.md) |

## Test note

**The two tests that matter most**

| Guarantee | Test | What it proves |
|---|---|---|
| A repeated claim never issues a second ticket | TC-CLM-02, `TicketClaimTest.issuesOneTicketWhenClaimIsRepeated` | Sends the same claim up to five times, then reads the buyer's tickets back: still one |
| A sold-out event is refused | TC-CLM-03, `TicketClaimTest.rejectsClaimWhenSoldOut` | Expects 409, then checks that the buyer has no ticket and no place was taken |

**Final result:** 45 test cases run as 82 tests, because some run once per row of a JSON file.
All 82 pass.

| Test class | Test cases | Tests run | Covers |
|---|---|---|---|
| `TicketClaimTest` | 12 | 23 | Claiming, retries, sold out, bad input |
| `TicketLookupTest` | 7 | 10 | Reading tickets by ID and by buyer |
| `EventTest` | 9 | 20 | Events: create, read, replace, delete |
| `TicketTypeTest` | 11 | 21 | Ticket types: create, read, replace, delete |
| `SalesTest` | 6 | 8 | Places left, sales and revenue |

Three problems in the API's contract were found and reported, not fixed: see the defect log in
[TESTPLAN.md](TESTPLAN.md), section 8.

## Run it

**You need:** Java 21 or later (`java -version`). Docker (`docker version`) and Node.js
(`node -v`) are only needed for steps 4 and 5. Maven is downloaded by the wrapper.

Steps 1 and 2 are enough to see the tests pass on your machine. The commands are for Windows, from
the root of the repository. On Linux and macOS, use `./api-tests/mvnw` instead of
`api-tests\mvnw.cmd`.

**1. Start the API** and leave it running. It is ready at `Started TicketsApiApplication`.

```bat
api-tests\mvnw.cmd --file api/pom.xml spring-boot:run
```

**2. Run the tests** in a second terminal. Success looks like `Tests run: 82, Failures: 0`.

```bat
api-tests\mvnw.cmd --file api-tests/pom.xml test -Dapi.baseUri=http://localhost:8080
```

**3. Explore by hand with Postman.** Import both files in `postman/`, choose the `local` environment
and run the collection from top to bottom. All 133 checks passed twice in a row without restarting
the API, because each run creates its own event and buyer.

**4. Run the tests in Docker, the way the pipeline does on every push.** The API from step 1 must
still be running. The exit code is 0 when every test passes, and 1 when one fails.

```bat
docker build --tag frontline-api-tests api-tests
docker run --rm --env API_BASE_URI=http://host.docker.internal:8080 frontline-api-tests
```

On Linux, use `--network host --env API_BASE_URI=http://localhost:8080` in the second command.

**5. Build the report** from the results of step 2, with the same Allure version as the pipeline.
Then open `allure-report/index.html`.

```bat
npm install --global allure@3.34.1
allure awesome api-tests/target/allure-results --output allure-report --single-file
```

The API's address is never in the code. Without one, the run stops and says how to give it.

## The pipeline

`.github/workflows/api-tests.yml` runs on every push to any branch, and on every pull request to
`main`:

1. Builds the API with its own tests, starts it, and waits until it answers.
2. Builds the Docker image and runs the suite in it.
3. Builds the Allure report and publishes it with the raw results, even when a test failed.
4. On `main` only, puts the report on the public page.

A failing test makes step 2 exit with 1, which turns the run red. Nothing in the project hides a
failure.

## Rationale

| Decision | Why | What it costs |
|---|---|---|
| Test the running API over HTTP | It is what the website uses: status, headers and body are all real | About a minute per run |
| Read the data back after a claim or a refusal | A correct-looking reply can hide a second ticket | An extra call or two per test |
| Check bodies against a JSON Schema that allows new fields | The coming ticket tiers will add fields, and must not break these tests | A schema is updated by hand when the contract changes |
| Keep test data in JSON files | A new case is a new row, not new code | The data and the test are in two files |
| Each test makes and deletes its own data, in random order | It passes on any copy of the API, any number of times | More calls per test |
| Do not fail the build for the contract problems found | This project may not fix the API, and a pipeline that is always red gets ignored | They must be followed up from the defect log |
| Import the API with its Git history | Its source can be proven unchanged | Its older commits show in this log |

## Files

| Path | What it is |
|---|---|
| `TESTPLAN.md` | Scope, test cases, defect log |
| `api/` | The API from the Spring Web lab, not modified |
| `api-tests/` | The Maven project with the suite, and its `Dockerfile` |
| `api-tests/src/test/java/.../tests/` | The test classes |
| `api-tests/src/test/java/.../base`, `specs`, `models`, `utils` | What the tests share: set-up, addresses, request bodies, helpers |
| `api-tests/src/test/resources/testdata/` | Input values and expected answers |
| `api-tests/src/test/resources/schemas/` | The shape of every reply |
| `postman/` | The collection used to explore the API, and its environment |
| `evidence/` | Proofs, and a sample report |

To check that the API is untouched, run `git rev-parse HEAD:api`. It prints
`d85f960e6cd2ebd7ff48bb1406a1405523aa40b6`, the fingerprint it had when it was imported in the
commit "Add 'api/' from commit '1513bef...'".

## How to add a test

- **Another value for an existing test:** add a row to its file in `testdata/`.
- **A new test case:** add it to `TESTPLAN.md`, then write the test with the same ID in `@TmsLink`.
- **A new field in a reply:** nothing breaks. Add it to the schema once the contract promises it.

## Known limits

- **Claims arriving at the same instant are not tested here.** The suite sends retries one after
  the other. The API's own `TicketConcurrencyTest` covers simultaneous claims. Sending them over
  HTTP too is the first thing I would add.
- **The report page is public,** like this repository. It shows invented buyers only.
- **Tickets stay in the API's memory until it restarts,** because the API has no way to delete one.
- **A failed download can still turn a run red,** but rarely. The pipeline keeps the image's
  libraries between runs, and downloads them all again only when `pom.xml` or the `Dockerfile`
  changes. If a download fails, no test ran: re-run the failed job.
- **Two libraries still have low or medium warnings:** `jackson-coreutils` 2.0 and `guava`
  33.7.2-jre, which REST Assured's schema validator brings in. They are used only in tests, on our
  own schema files.
- **Two test data files have lines over 100 characters,** because they hold the longest email.
