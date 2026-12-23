## [0.14.0](https://github.com/joutio/joutio-bff/compare/v0.13.0...v0.14.0) (2026-12-23)

### ⚠ BREAKING CHANGES

* the player API is replaced by screens, feed signals and actions (docs/api); schema reset (V1 only).

Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01SY4koa9iWd37JKs7uutTNQ

### Features

* assemble screens, push a personal feed and leave every ruling to the services ([327b44d](https://github.com/joutio/joutio-bff/commit/327b44dd65dc958314d4be0ee3f5ae21c3c643e5))

## [0.13.0](https://github.com/joutio/joutio-bff/compare/v0.12.0...v0.13.0) (2026-12-16)

### ⚠ BREAKING CHANGES

* **bff:** enrich session domain and split presence ownership

### Code Refactoring

* **bff:** enrich session domain and split presence ownership ([5783ef2](https://github.com/joutio/joutio-bff/commit/5783ef27f25fe6569a5b1f2097274d35e1632cfa))

## [0.12.0](https://github.com/joutio/joutio-bff/compare/v0.11.0...v0.12.0) (2026-12-16)

### ⚠ BREAKING CHANGES

* **bff:** player_session is recreated (V5) with session_channel; a
disconnect cancels a matchmaking search after the 10 s grace.

### Code Refactoring

* **bff:** simple session, ports in application, aggregates named after their concept ([0313ef8](https://github.com/joutio/joutio-bff/commit/0313ef823881901b03dca35f571baa46b3721a65))

## [0.11.0](https://github.com/joutio/joutio-bff/compare/v0.10.0...v0.11.0) (2026-12-16)

### ⚠ BREAKING CHANGES

* **bff:** presence_session table renamed player_session.

### Code Refactoring

* **bff:** session context owns the connected player ([52e80ff](https://github.com/joutio/joutio-bff/commit/52e80ffacc57992d46e5e8083586ce52398ff189))

## [0.10.0](https://github.com/joutio/joutio-bff/compare/v0.9.0...v0.10.0) (2026-12-16)

### ⚠ BREAKING CHANGES

* **bff:** catalog schema names change (same JSON); unused note field
removed from approve-question, resubmit-question and delete-question.

### Code Refactoring

* **bff:** rigorous hexagonal DDD per BFF context ([50615df](https://github.com/joutio/joutio-bff/commit/50615dfe5b31b4de9d72f4c3d2919e1dac3dfdc3))

## [0.9.0](https://github.com/joutio/joutio-bff/compare/v0.8.4...v0.9.0) (2026-12-15)

### ⚠ BREAKING CHANGES

* **bff:** /api/push/** routes are removed. Mobile devices use the
catalog commands register-push-device and unregister-push-device.

### Features

* **bff:** register push devices through the catalog, drop Web Push ([07471dd](https://github.com/joutio/joutio-bff/commit/07471dd5eb1093b4ce6ecdda051a42c63e8eedfd))

## [0.8.4](https://github.com/joutio/joutio-bff/compare/v0.8.3...v0.8.4) (2026-12-15)

### Bug Fixes

* **deps:** bump joutio-parent to 0.8.1 ([4528a78](https://github.com/joutio/joutio-bff/commit/4528a7849de9934a3d2c8521dfbd437ac7e7457c))

## [0.8.3](https://github.com/joutio/joutio-bff/compare/v0.8.2...v0.8.3) (2026-12-15)

### Bug Fixes

* **query:** relay query payloads through Axon's QueryBus with joutio-parent 0.8.0 ([d8a42d7](https://github.com/joutio/joutio-bff/commit/d8a42d780bbfd0b6f9bff9a600d329e28b682036)), closes [BusSerializer#payloadJson](https://github.com/joutio/BusSerializer/issues/payloadJson)

## [0.8.2](https://github.com/joutio/joutio-bff/compare/v0.8.1...v0.8.2) (2026-12-15)

### Bug Fixes

* **bff:** pin published domain contracts ([0b27a8b](https://github.com/joutio/joutio-bff/commit/0b27a8b3096b4d7ebedd453e9c6e7b85a1ca2e1c))

## [0.8.1](https://github.com/joutio/joutio-bff/compare/v0.8.0...v0.8.1) (2026-12-15)

### Bug Fixes

* **bff:** never reopen relays of an ended STOMP session ([2183a00](https://github.com/joutio/joutio-bff/commit/2183a00b8f416596b30cef915bf4f93c0887aaf2))

## [0.8.0](https://github.com/joutio/joutio-bff/compare/v0.7.0...v0.8.0) (2026-12-14)

### Features

* **bff:** relay raw query values and stream notification toasts ([ed86cd0](https://github.com/joutio/joutio-bff/commit/ed86cd0972208fa8db9aac722cead53e3cd0b396))

## [0.7.0](https://github.com/joutio/joutio-bff/compare/v0.6.2...v0.7.0) (2026-12-10)

### ⚠ BREAKING CHANGES

* **bff:** the former REST read routes are gone and live query frames carry the whole value.

### Features

* **bff:** serve every read from the catalogue and push whole values ([0dc4015](https://github.com/joutio/joutio-bff/commit/0dc4015b1787471fe3fe159e8a366bf4a13c6c1d))

## [0.6.2](https://github.com/joutio/joutio-bff/compare/v0.6.1...v0.6.2) (2026-12-10)

### Bug Fixes

* **bff:** answer the id of created aggregates and read typed search pages ([d9301b2](https://github.com/joutio/joutio-bff/commit/d9301b2ac58d2a68760dc1fd72459e340ef2e68b))

## [0.6.1](https://github.com/joutio/joutio-bff/compare/v0.6.0...v0.6.1) (2026-12-10)

### Bug Fixes

* **bff:** describe single-value identifiers and value objects flat in the catalog contract ([9f368b2](https://github.com/joutio/joutio-bff/commit/9f368b23104f710ac1544fcc5334c09791384fb0))

## [0.6.0](https://github.com/joutio/joutio-bff/compare/v0.5.0...v0.6.0) (2026-12-10)

### ⚠ BREAKING CHANGES

* **bff:** edit-topic, edit-question, set-topic-member,
set-topic-official and set-notification-preference are replaced by granular
commands (update-topic-*, update-question-*, add-topic-member,
update-topic-member-role, update-topic-official,
enable/disable-notification-category); resolve-question-report loses its
resolution field in favour of dismiss-question-report; paged reads return
SearchResponse; resources serve the new records and fact events.

### Features

* **bff:** relay the ADR 0004 fact contracts and count presence sessions ([05be640](https://github.com/joutio/joutio-bff/commit/05be6408e83cee57a3977afb0ade6c0f2fcce30d))

## [0.5.0](https://github.com/joutio/joutio-bff/compare/v0.4.0...v0.5.0) (2026-12-08)

### ⚠ BREAKING CHANGES

* **commands:** CommandResult is now { id }.

### Bug Fixes

* **commands:** drop the always-null version from CommandResult ([051e2fc](https://github.com/joutio/joutio-bff/commit/051e2fcbc9f1a95168a5b6bb059d9874f56626ff))

## [0.4.0](https://github.com/joutio/joutio-bff/compare/v0.3.0...v0.4.0) (2026-12-08)

### ⚠ BREAKING CHANGES

* serve the account, progression and notification records and their domain events

### Features

* serve the account, progression and notification records and their domain events ([a4f6a8f](https://github.com/joutio/joutio-bff/commit/a4f6a8f321220dbcb02176be23f198c17587da72))

## [0.3.0](https://github.com/joutio/joutio-bff/compare/v0.2.0...v0.3.0) (2026-12-03)

### ⚠ BREAKING CHANGES

* followed-topics, topic-stats, topic-team, topic-queue,
topics-by-member and question-reports are removed.

### Features

* serve the topic records and their domain events ([0530221](https://github.com/joutio/joutio-bff/commit/053022146be69b9396e506112c08941026216fa8))

## [0.2.0](https://github.com/joutio/joutio-bff/compare/v0.1.0...v0.2.0) (2026-12-03)

### ⚠ BREAKING CHANGES

* **rooms:** the rooms-by-player query, the /topic/rooms/{id} and
/topic/matchmaking/tickets/{id} aggregate streams, GET /api/rooms/{id}/events
and GET /api/matchmaking/tickets/{id}/events are removed, along with
AggregateStream and EventEnvelopeResponse.

### Features

* **rooms:** relay the room and ticket records and their domain events ([2c56d6e](https://github.com/joutio/joutio-bff/commit/2c56d6e2bc3737982bc947047ba1340d9313789e))

## [0.1.0](https://github.com/joutio/joutio-bff/compare/v0.0.3...v0.1.0) (2026-12-03)

### ⚠ BREAKING CHANGES

* **catalog:** active-games, /topic/games/{id}, GET /api/games/{id}/events
and GET /api/games/{id}/result are removed.

### Features

* **catalog:** serve games through the game query ([2e04de0](https://github.com/joutio/joutio-bff/commit/2e04de072baa7ba5815afc0d2aad764c3dd3b71a))

## [0.0.3](https://github.com/joutio/joutio-bff/compare/v0.0.2...v0.0.3) (2026-12-03)

### Performance Improvements

* **deps:** bump joutio-parent to 0.0.3 ([6ddac56](https://github.com/joutio/joutio-bff/commit/6ddac56a936004b3698c44281346a5b31b8ba4d4))

## [0.0.2](https://github.com/joutio/joutio-bff/compare/v0.0.1...v0.0.2) (2026-12-03)

### Bug Fixes

* **deps:** bump joutio-parent to 0.0.2 ([39afc87](https://github.com/joutio/joutio-bff/commit/39afc87b8c6972d27fb47a682b2bdc8ab3c6961b))

## [0.0.1](https://github.com/joutio/joutio-bff/compare/v0.0.0...v0.0.1) (2026-12-02)

### Bug Fixes

* first release ([485e511](https://github.com/joutio/joutio-bff/commit/485e511f9092666a8481aae3976c429374382306))
