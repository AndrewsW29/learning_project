# Gym platform: all deliverables

Everything from this project in one folder.

## 01-research
- `database-design-research.md`: the research and design write-up (modules, tables, training styles, diets, rules). Exported from the Claude doc, so the module-map diagram that sits in the doc is replaced by a text placeholder. The live doc has it: https://claude.ai/artifact/6xL6XymH9QBMs4kbZ7Jwbz

## 02-database
- `schema.sql`: PostgreSQL 16 schema. 47 tables, 4 views, 36 enums, row-level security per gym.
- `sample_data.sql`: demo data (Iron Works Gym, Ana Admin, Tom Trainer, Chris Client). Load it after `schema.sql`.

## 03-api
- `openapi.yaml`: OpenAPI 3.0.3 spec for the database. 124 operations, 76 paths, 195 schemas. Open it in Swagger Editor, Swagger UI, Redoc or Postman.
- The spec was checked with custom scripts (references, enums, columns, examples) and 41 request examples were run against a real Postgres database. No external OpenAPI validator was available, so run one on your side before relying on it.

## 04-design
- `project/`: the source of the design canvas. 11 screens: 1 design-language board, 3 web pages (coach dashboard, client page, program builder), 4 iOS screens and 3 Android screens.
- The canvas is meant to be viewed live, where the screens link to each other and the notes show which API calls each screen uses: https://claude.ai/artifact/GnYfbbrigJZdRPAYb4Hknv
- The `.dc.html` files were not tested as stand-alone pages outside the canvas.
