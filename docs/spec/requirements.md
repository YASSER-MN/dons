# Requirements

Each line is one testable requirement. A test names its requirement with `@Req("ID")`.
A build test fails when a requirement with the status `done` has no test, or when a test names an unknown ID.

Status values: `planned`, `done`.

## Functional

| ID | Requirement | Status |
|---|---|---|
| F-01 | A registered person can publish a listing for an object to give. | done |
| F-02 | A listing has a title, a description, the condition of the object, a publication date, a geographic zone, a delivery mode (hand delivery only, or shipping possible) and a list of keywords. | done |
| F-03 | Anyone can search the listings. | done |
| F-04 | A search can filter by zone, keywords, condition, delivery mode and free text. The filters combine with AND. | done |
| F-05 | Search results come in pages, newest first, in a stable order. | done |
| F-06 | A registered person can save a search. | planned |
| F-07 | When a new listing matches a saved search, the owner of the search gets a notification. | planned |
| F-08 | The owner can turn the notifications of each saved search off and on. | planned |
| F-09 | The operator can turn all notifications off with one configuration property. | planned |
| F-10 | A registered person can add a listing to the favourites and remove it. | planned |
| F-11 | A registered person can group several listings of one donor into a lot for one grouped transaction. A lot never mixes donors. | planned |
| F-12 | Two persons can exchange messages inside the platform to arrange a donation. Only the participants can read a conversation. | planned |
| F-13 | The donor can edit a listing, mark it as given and delete it. | done |
| F-14 | A person can register, log in and log out. | done |

## Technical

| ID | Requirement | Status |
|---|---|---|
| T-01 | The application is one executable JAR with an embedded web server. | planned |
| T-02 | In the `dev` profile the database is embedded and in memory. `java -jar` with no argument starts this profile with demo data. | planned |
| T-03 | In the `prod` profile the application uses a database server through environment variables. Startup fails when one is missing. | planned |
| T-04 | The application keeps no server-side session. Any instance can answer any request. | done |
| T-05 | Behind a reverse proxy, links, redirects and cookies use the public scheme, host and port. Configuration alone enables this. | planned |
| T-06 | The application works under a URL prefix with no code change. | done |
| T-07 | The web interface is server-rendered HTML that works with no JavaScript. | done |
| T-08 | Each resource has one URL. HTML and hypermedia JSON are two representations of that URL, selected by `Accept`. | done |
| T-09 | A client that knows only the root URL and the link relations can reach every function. | planned |
| T-10 | The interface exists in French (default) and in English, selected by `Accept-Language`. | planned |

## HTTP

| ID | Requirement | Status |
|---|---|---|
| H-01 | GET and HEAD change no state. PUT and DELETE are idempotent. | done |
| H-02 | A creation with POST answers 201 with `Location` to an API client, and 303 to the new resource after an HTML form. | done |
| H-03 | An HTML form POST that succeeds answers 303. A validation error answers 422 with the form and its messages. | done |
| H-04 | A method that the resource does not support answers 405 with `Allow`. | done |
| H-05 | When no representation matches `Accept`, the answer is 406 with `Link` alternates. | done |
| H-06 | A request body of an unsupported type answers 415. A 415 to a PATCH request also sends `Accept-Patch`, and the OPTIONS answer of a resource with PATCH names its patch types in `Accept-Patch`. | done |
| H-07 | A GET answer carries the entity tag that the `etag` key of its contract row names. Each GET response states `Cache-Control` and `Vary`. | done |
| H-08 | A conditional GET with a current validator answers 304 with the `ETag`, `Cache-Control` and `Vary` of the 200 response. | done |
| H-09 | A PUT, PATCH or DELETE on a resource with editable state needs `If-Match` or `If-Unmodified-Since`: 428 when both are missing, 412 when the validator is old. A set-membership resource (favourite, lot item) needs no precondition. | done |
| H-10 | A response that depends on the user is `private`. A shared cache never stores it. | done |
| H-11 | A deleted listing answers 410. An unknown URL answers 404. | done |
| H-12 | A protected resource with no valid credentials answers 401 with `WWW-Authenticate` to an API client and 303 to the login page to a browser. A forbidden action on a visible resource answers 403. A private resource of another user answers 404. | planned |
| H-13 | Errors for API clients use `application/problem+json`. Errors for browsers are HTML pages. | done |
| H-14 | URLs are opaque identifiers. A segment that names a collection is a plural noun; the other fixed segments are nouns (`me`, `form`, `login`, `logout`). No verb, no file extension, no technology name, no state in the path. | done |
| H-15 | A collection gives `next` and `prev` links. A client never computes a page URL. | done |

## Security

| ID | Requirement | Status |
|---|---|---|
| S-01 | Passwords are stored as bcrypt hashes only. | done |
| S-02 | Each state-changing request from a browser carries a CSRF token. | planned |
| S-03 | HTML templates escape all output. | done |
| S-04 | SQL uses bound parameters only. | done |
| S-05 | Each write checks the owner on the server: donor, participant or creator. | done |
| S-06 | A redirect target taken from the request is a local path only. | done |
| S-07 | The login answer is the same for an unknown user and for a wrong password. | done |
| S-08 | The authentication cookie is `HttpOnly`, `SameSite=Lax`, and `Secure` on HTTPS. | done |
| S-09 | A request binds to an input record only. No domain object is bound from a request. | done |
| S-10 | Responses carry `Content-Security-Policy`, `X-Content-Type-Options`, `X-Frame-Options` and `Referrer-Policy`. | done |
| S-11 | Spring Boot's default user is never created. In the `prod` profile, the application creates no account by itself. | done |

## Delivery

| ID | Requirement | Status |
|---|---|---|
| L-01 | `./mvnw verify` builds the application and runs all tests on JDK 21 or later. | planned |
| L-02 | `./mvnw spring-boot:run` starts the application. | planned |
| L-03 | Unit tests and functional tests exist for each resource. | planned |
| L-04 | The archive holds the source, the `.git` folder and the PDF report. A build from the unzipped folder passes. | planned |
| L-05 | The PDF report explains the architecture, the data model and the approach. For each resource type it gives the representations, the URL scheme and the methods. It names the author. | planned |
