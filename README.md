# Active Correlation IDs Demo

This project implements the active trace-id flag idea from the blog post and includes a runnable calculator web demo.

## What is implemented

- `ActiveTraceId` parser for trace ids with optional uppercase flag suffixes (for example `uuid-LD`)
- `ActiveTraceIdFilter` servlet filter that:
  - reads or creates `X-Trace-Id`
  - exposes parsed trace info in request attributes
  - maps known flags to MDC keys (`traceDebugEnabled`, `traceRouteDebugBinary`)
- Standalone demo web application (`DemoServer`) with:
  - calculator API (`POST /api/calculate`)
  - minimal frontend to build trace ids and choose `L`/`D` flags
  - request/response visualization (including full trace id and generated cURL)
- Runtime debug logging gate:
  - debug-level log lines are emitted only if the incoming trace id has `L`

## Run

```bash
mvn -DskipTests compile
java -cp target/classes io.github.mmpataki.activetraceid.demo.DemoServer
```

Open `http://localhost:8080`.

## Request format

- Header: `X-Trace-Id: <base-id>-<flags>` (flags optional)
- Body:

```json
{
  "left": 10,
  "right": 2,
  "operator": "/"
}
```

## Logging behavior

- With `L`: info + debug lines for that request.
- Without `L`: info only.
