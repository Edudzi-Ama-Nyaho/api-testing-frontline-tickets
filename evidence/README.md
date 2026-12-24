# Evidence

| File | What it proves |
|---|---|
| [retry-bug-caught.txt](retry-bug-caught.txt) | A retry that secretly saves a second ticket turns TC-CLM-02 red |
| [sold-out-bug-caught.txt](sold-out-bug-caught.txt) | Selling one ticket too many turns TC-CLM-03 red |
| [sample-allure-report.html](sample-allure-report.html) | What the founder sees after a run. Download it and open it in a browser |

The two bugs were put into a throwaway copy of the API on 24 December 2026. The API in this
repository was never changed, and the tests were the ones on `main` at the time.

The sample report was built by the pipeline from a run on `main`. The latest one is always at
https://edudzi-ama-nyaho.github.io/api-testing-frontline-tickets/
