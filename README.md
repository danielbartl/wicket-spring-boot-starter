# Wicket Spring Boot Starter

**[Project page](https://danielbartl.github.io/wicket-spring-boot-starter/)**

A lightweight, zero-boilerplate starter that integrates **Apache Wicket 11** (10 up to starter 0.3.x) with **Spring Boot 4.x**. It configures the Wicket web context automatically, bridges Spring injection into Wicket components, and enables simple configuration via `application.properties` or `application.yml`.

---

## Motivation

Running Wicket on Spring Boot always needs the same handful of pieces: a `WebApplication`, a filter
registration for it, and a `SpringComponentInjector` so that `@SpringBean` works. None of it is
difficult, but it is the same every time, it is easy to get subtly wrong, and it is the first thing
standing between someone and a running Wicket page.

This starter supplies exactly those pieces and then gets out of the way. Everything past that point
is ordinary Wicket and ordinary Spring, documented in their own projects.

**Staying small is the point, not a limitation.** A deliberately narrow starter is cheap to keep
alive: when Wicket or Spring Boot publishes a new major version, there is very little surface to
re-verify, and each release pins one Wicket version against the Spring Boot lines it has been tested
with (see the [Compatibility Matrix](#compatibility-matrix)).

It also makes a good starting point for teaching Wicket: the whole auto-configuration fits on a
screen, so nothing about how Wicket and Spring Boot meet stays hidden. Pointing a
[Spring Initializr](#using-it-from-your-own-spring-initializr) at it makes a new Wicket project one
click away.

### Is this the right starter for you?

There is an established alternative, [`MarcGiffing/wicket-spring-boot`][giffing]
(`com.giffing.wicket.spring.boot.starter`), which is a much broader integration: Spring Security,
native WebSockets, bean validation, CSRF protection, several serializers, session datastores,
monitoring and a set of development-mode helpers.

Pick that one if you want those batteries included. Pick this one if you would rather start from the
smallest thing that works and add what you need yourself. They solve the same problem with opposite
philosophies, and neither is a replacement for the other.

If you want Wicket as part of a whole stack instead, the [fullstack4j Spring Boot Starter][fullstack4j]
builds on this one and adds Wicket Oat, Spring Modulith and MongoDB, at versions that work together.

[giffing]: https://github.com/MarcGiffing/wicket-spring-boot
[fullstack4j]: https://github.com/danielbartl/fullstack4j-spring-boot-starter

---

## Features

- **Auto-Configuration**: Automatically registers Wicket's `WicketFilter` in Spring Boot's embedded servlet container.
- **Auto-Discovery**: Detects any subclass of Wicket's `WebApplication` registered as a Spring bean/component and binds it.
- **Spring Injection Support**: Automatically adds `SpringComponentInjector` to the application, allowing you to use `@SpringBean` to inject Spring-managed components directly into Wicket Pages and Panels.
- **Externalized Settings**: Configure Wicket's execution mode (`DEVELOPMENT` vs `DEPLOYMENT`) and the filter's path, name and order directly from Spring properties.
- **IDE Auto-Completion Support**: Ships with built-in configuration metadata, enabling auto-completion and documentation tooltips for Wicket properties in popular IDEs (IntelliJ, Eclipse, VS Code).
- **Spring MVC Coexistence**: Requests Wicket does not handle fall through to Spring MVC, so `@RestController` endpoints work next to Wicket pages.
- **HTTP Statuses for Exceptions**: A page lets a "not found" or "refused" from your services through, and the starter answers it with its status, as Spring MVC does: `@ResponseStatus` and `ResponseStatusException` work in Wicket pages too.
- **Spring Security Support**: When your application has Spring Security, Wicket's forms and Ajax calls work without a CSRF token while Wicket's resource isolation guards them, Wicket's CSS and scripts load before sign-in, and refusals from `@PreAuthorize` send visitors to sign-in or answer 403. Your security configuration needs nothing for it.
- **DevTools Support**: Works with `spring-boot-devtools` out of the box: automatic restarts, the back button and restored pages keep working with `@SpringBean` fields.
- **Test Starter**: `wicket-spring-boot-starter-test` brings `WicketTester` at the matching Wicket version, and `@WicketTest` hands each test a tester running your application with `@SpringBean` injection.

---

## How It Works

The starter contributes two auto-configurations: `WicketAutoConfiguration`, and
`WicketSecurityAutoConfiguration` for applications that have Spring Security (see
[Using Spring Security](#using-spring-security)). `WicketAutoConfiguration` applies only when all of
the following hold:

- the application is a **servlet** web application (a reactive application is left alone);
- Wicket's `WebApplication` and `WicketFilter` are on the classpath;
- `wicket.enabled` is not set to `false`.

When it applies, it contributes:

| Bean | What it does |
|---|---|
| `webApplication` | The Wicket `WebApplication`. Falls back to a built-in default (see below) if you have not defined one. |
| `springComponentInjectorRegistrar` | Adds Wicket's `SpringComponentInjector` to every `WebApplication` bean as soon as it is created, which is what makes `@SpringBean` work inside pages and components, and already in your application's `init()`. |
| `wicketFilterRegistration` | Registers `WicketFilter` with the servlet container, mapped at `wicket.filter-path`, taking the dispatcher types in `wicket.dispatcher-types`, and passing Wicket's filter-mapping and `configuration` init parameters from your settings. |
| `springExceptionMapperRegistrar` | Answers exceptions that carry an HTTP status with that status (see [Refusals and missing records](#refusals-and-missing-records)). |

### Refusals and missing records

A page loads its data from your services, and those report a missing record or a refusal by
throwing. Wicket catches every exception itself and would answer each of them with its internal
error page (500). The starter answers them the way Spring MVC does instead: when an exception in the
cause chain is a `ResponseStatusException` (any Spring `ErrorResponse`), or its class is annotated
with `@ResponseStatus`, the response gets that status:

```java
@ResponseStatus(HttpStatus.NOT_FOUND)
public class TicketNotFoundException extends RuntimeException {
    // ...
}

public class TicketPage extends WebPage {

    @SpringBean
    private Tickets tickets;

    public TicketPage(PageParameters parameters) {
        // throws TicketNotFoundException: the response is a 404
        Ticket ticket = tickets.find(parameters.get("id").toLong());
        // ...
    }
}
```

The same exception class then works in your REST controllers and in your Wicket pages. An Ajax call
keeps Wicket's handling, since Wicket's Ajax script can't show a bare status: it sends the browser
to Wicket's error page, or calls your failure handlers if you set Wicket's Ajax error strategy so.
Everything else is Wicket's as before. If your application sets an exception mapper of its own in `init()`, it
keeps it; set `wicket.exception-statuses.enabled=false` to keep Wicket's.

### Error pages

The container shows its error page for such a status. To make your own error pages Wicket pages, let
the Wicket filter take the container's error dispatches, and map the statuses to mounted pages:

```properties
wicket.dispatcher-types=REQUEST,ERROR
```

```java
@Bean
ErrorPageRegistrar errorPages() {
    return registry -> registry.addErrorPages(
            new ErrorPage(HttpStatus.FORBIDDEN, "/errors/403"),
            new ErrorPage(HttpStatus.NOT_FOUND, "/errors/404"));
}
```

```java
// in your WebApplication's init()
mountPage("/errors/403", AccessDeniedPage.class);
mountPage("/errors/404", NotFoundPage.class);
```

Keep such pages stateless, so that Wicket renders them within the error dispatch: a stateful page is
answered with a redirect to its rendered version, and the status would be lost. With Spring
Security, make `/errors/**` public: it authorizes error dispatches too.

### Using Spring Security

When your application has Spring Security (`spring-boot-starter-security`),
`WicketSecurityAutoConfiguration` fits Wicket to it. The starter doesn't bring Spring Security itself,
and your security configuration doesn't have to know about Wicket: the starter contributes
`Customizer<HttpSecurity>` beans, which Spring Security applies to every `SecurityFilterChain` it
builds.

- **CSRF.** Wicket's forms and Ajax calls carry no Spring Security CSRF token, so Spring's CSRF check
  would refuse every one of them. The starter leaves exactly the calls of a page's listeners (form
  submits, Ajax calls, links) to Wicket, and installs Wicket's `ResourceIsolationRequestCycleListener`,
  which refuses them when they come from another site, judged by the browser's `Sec-Fetch-Site` and
  `Origin` headers. The two always come together. Spring MVC endpoints, Wicket's resources and page
  renders keep Spring's CSRF check. A resource isolation listener your application installs itself
  is kept.
- **Wicket's resources.** Everyone may load the CSS, scripts and images packaged with Wicket and with
  your components (`/wicket/resource/...`), so that a landing or sign-in page built with Wicket looks
  right before sign-in. Resources your application generates there, such as a download, and page
  URLs stay behind your rules. This applies when you configure `authorizeHttpRequests`; set
  `wicket.security.public-resources=false` to leave the packaged files behind your rules as well.
- **Refusals.** An `AccessDeniedException` (from `@PreAuthorize`, for example) or an
  `AuthenticationException` that reaches Wicket is handed back to Spring Security, which answers it as
  for Spring MVC: an anonymous visitor is sent to sign-in and returns to the page afterwards, a signed-in
  user gets 403. For that, a small filter runs in each security filter chain, directly below Spring
  Security's exception handling. Wicket keeps the refusal, as without Spring Security, in an Ajax
  call (its script can't follow a redirect to sign-in), for requests no security filter chain with
  exception handling covers, and when a request cycle listener of your own answers it first.

What stays yours: signing out (a `POST` to Spring Security's `/logout` with its CSRF token, which
your UI library's user menu has to send), your sign-in page, and your error pages (see
[Error pages](#error-pages)). Set `wicket.security.enabled=false` to switch all of this off.

**In tests with `WicketTester`.** `@WicketTest` starts your application with Spring Security, so
Wicket's resource isolation is installed, but a `WicketTester` runs no security filter chain and its
requests carry no Fetch Metadata headers:

- Wicket can't tell where the tester's form submits and link clicks come from, and refuses them with
  403. (Its Ajax requests carry an `Origin` header and pass.) Wrap the tester with
  [wicket-testkit](#finding-components-by-what-they-are)'s `sameOrigin()`, which sends
  `Sec-Fetch-Site: same-origin` with every request, as a browser does on your application's own
  pages. Or call `tester.addRequestHeader("Sec-Fetch-Site", "same-origin")` before each of them: it
  lasts for one request only.

  ```java
  @WicketTest
  class OrderPageTest {

      @Test
      void savesTheOrder(WicketTester tester) {
          WicketTestkit.of(tester).sameOrigin();
          tester.startPage(OrderPage.class);

          tester.newFormTester("form").submit();

          tester.assertRenderedPage(OrderSavedPage.class);
      }
  }
  ```
- A refusal can't be handed back to Spring Security. The tester throws it, wrapped in a
  `WicketRuntimeException`: an `AccessDeniedException`, or an
  `AuthenticationCredentialsNotFoundException` if the test signs no one in. With
  `tester.setExposeExceptions(false)`, the page answers 500 instead. Assert the exception there, and
  check the sign-in redirect and the 403 over HTTP, as the starter's `spring-security` integration
  test does.

The test starter's `spring-security` integration test, under `wicket-spring-boot-starter-test/src/it`,
is a small secured application whose pages are tested this way.

### Living alongside Spring MVC

The starter brings `spring-boot-starter-webmvc`, so your application also has Spring MVC available.
Wicket's filter is mapped at `/*` but forwards anything it does not handle further down the filter
chain, so `@RestController` endpoints keep working next to Wicket pages:

```java
@RestController
class GreetingController {

    @GetMapping("/api/greeting")
    String greeting() {
        return "hello";
    }
}
```

With the defaults, `/api/greeting` reaches the controller while `/` renders your Wicket home page.
If you would rather keep the two strictly apart, confine Wicket to its own prefix with
`wicket.filter-path=/app/*`.

### Deploying as a WAR

The starter brings an embedded Tomcat, but it does not commit you to it. Spring Boot's usual recipe
for deploying to an external servlet container works unchanged — set `war` packaging, extend
`SpringBootServletInitializer`, and re-declare the container at `provided` scope:

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-tomcat</artifactId>
    <scope>provided</scope>
</dependency>
```

A direct declaration wins over the transitive one, so the embedded container is demoted to
`provided` and stays out of `WEB-INF/lib` while Wicket and the starter are packaged as normal.

### Using Spring Boot DevTools

The starter works with `spring-boot-devtools` out of the box. It ships a
`META-INF/spring-devtools.properties` that loads the Wicket jars (this starter and any wicketstuff
modules included) in DevTools' restart classloader, next to your own classes. Without it, Wicket would restore stored pages
(e.g. on the back button) against a stale copy of your classes and fail with a
`ClassCastException` on every `@SpringBean` field.

Every other library that references Wicket types has to move along, or the two classloaders
mismatch the other way round. Libraries named `wicket-*`, such as Wicket Oat, are covered already. For
one with another name, such as [Shadwick](https://github.com/danielbartl/shadwick), add a
`META-INF/spring-devtools.properties` of your own under `src/main/resources`, unless the library
ships one:

```properties
restart.include.shadwick=/shadwick-[\\w.-]+\\.jar
```

DevTools reads every such file on the classpath and adds up their patterns, so yours adds to the
starter's instead of replacing it.

On a restart your session survives, but by default the pages in it do not: Wicket keeps them in
the servlet container's temporary directory, and Spring Boot creates a new one for every start of
the embedded Tomcat. Requesting an old page then simply renders it afresh. To keep page state across
restarts as well, give Tomcat a fixed base directory in development:

```properties
server.tomcat.basedir=target/tomcat
```

---

## Dependency Configuration

This is the only dependency you need: it brings Apache Wicket, the Wicket/Spring bridge and the
embedded servlet container with it. Add it to your Maven `pom.xml` (check
[Maven Central](https://central.sonatype.com/artifact/dev.jbaby/wicket-spring-boot-starter)
for the latest released version):

```xml
<dependency>
    <groupId>dev.jbaby</groupId>
    <artifactId>wicket-spring-boot-starter</artifactId>
    <version>0.4.0</version>
</dependency>
```

For tests, add the test starter next to it, in test scope and at the same version as the starter
(it exists from 0.2.0 on). It brings Wicket's `WicketTester` at the same Wicket version, Spring
Boot's test starter, and [`@WicketTest`](#testing-pages-with-wickettester). Version 0.3.x also
brought [wicket-testkit](#finding-components-by-what-they-are); from 0.4.0 on it doesn't:

```xml
<dependency>
    <groupId>dev.jbaby</groupId>
    <artifactId>wicket-spring-boot-starter-test</artifactId>
    <version>0.4.0</version>
    <scope>test</scope>
</dependency>
```

`wicket-tester` has to come from a dependency of its own: it brings JUnit and AssertJ, which don't
belong in your application, and Maven never passes test-scoped dependencies on to the projects using
a library.

---

## Compatibility Matrix

Ensure you match the correct starter version with your Spring Boot and Java environment:

| Starter Version | Apache Wicket | Spring Boot | Spring Framework | Java |
| :--- | :--- | :--- | :--- | :--- |
| **`0.4.x`** (Current) | `11.1.x` | `4.0.x`, `4.1.x`, `4.2.x` | `7.0.x`, `7.1.x` | 21 to 26 |
| `0.3.x` | `10.11.x` | `4.0.x`, `4.1.x` | `7.0.x` | 17 to 25 |
| `0.2.x` | `10.11.x` | `4.0.x`, `4.1.x` | `7.0.x` | 17 to 25 |
| `0.1.x` | `10.11.x` | `4.0.x`, `4.1.x` | `7.0.x` | 17 to 25 |

Up to 0.3.x, Java 26 and later are not supported: Wicket 10.11 fails to create `@SpringBean`
proxies for beans declared as classes there, because Java 26 no longer lets ByteBuddy define classes
through `Unsafe`. Wicket 11, and with it 0.4.0, creates them correctly; `SpringBeanClassProxyTest`
checks it.

Compatibility is checked by the integration tests under `wicket-spring-boot-starter/src/it`:
projects shaped like ones generated by Spring Initializr, inheriting from `spring-boot-starter-parent`
so they run against exactly the library versions Spring Boot manages. `boot-managed-versions` has
the starter alone; `spring-security` adds Spring Security and checks, over real HTTP, what
[Using Spring Security](#using-spring-security) promises. The test starter's own, under
`wicket-spring-boot-starter-test/src/it`, tests a secured application's pages with `@WicketTest` and
wicket-testkit. Every build runs them against the Spring Boot version in the parent pom; to check
another supported line, run from the starter's or the test starter's module:

```bash
mvn verify -Dspring-boot.version=4.0.8
```

---

## The Default Page

Add the dependency, start the application, and you already have a running Wicket application: with
no `WebApplication` bean of your own, the starter registers a built-in one that serves a placeholder
home page telling you how to replace it.

That default disappears the moment you declare your own `WebApplication` bean, which is what the
Quickstart below does. It exists so a freshly generated project runs and shows something, not as a
page you are meant to keep.

---

## Quickstart

### 1. Create a Wicket Application Component
Subclass `WebApplication` and register it as a Spring bean using `@Component`:

```java
package com.example;

import org.apache.wicket.Page;
import org.apache.wicket.protocol.http.WebApplication;
import org.springframework.stereotype.Component;

@Component
public class WicketApplication extends WebApplication {

    @Override
    public Class<? extends Page> getHomePage() {
        return HomePage.class;
    }

    @Override
    protected void init() {
        super.init();
        // Additional custom Wicket configurations...
    }
}
```

### 2. Inject Spring Beans into Pages
Any Spring bean can be injected, for example a simple service:

```java
package com.example;

import org.springframework.stereotype.Service;

@Service
public class MySpringService {

    public String sayHello() {
        return "Hello from Spring!";
    }
}
```

Use Wicket's standard `@SpringBean` annotation to inject it into a page:

```java
package com.example;

import org.apache.wicket.markup.html.WebPage;
import org.apache.wicket.markup.html.basic.Label;
import org.apache.wicket.spring.injection.annot.SpringBean;

public class HomePage extends WebPage {
    private static final long serialVersionUID = 1L;

    @SpringBean
    private MySpringService mySpringService;

    public HomePage() {
        add(new Label("message", mySpringService.sayHello()));
    }
}
```

Pages stay serializable, because Wicket injects a lightweight proxy rather than the bean itself. For
a bean without a default constructor, such as any service with constructor injection, Wicket creates
that proxy with [Objenesis](https://objenesis.org); the starter brings it at runtime scope.

Every Wicket page needs its markup, in an HTML file named after the class. Put it in
`src/main/resources/com/example/HomePage.html`: Maven only copies resources from
`src/main/resources`, so an HTML file next to the Java source would not end up on the classpath.

```html
<!DOCTYPE html>
<html xmlns:wicket="http://wicket.apache.org">
<body>
    <h1 wicket:id="message"></h1>
</body>
</html>
```

### 3. Bootstrap your Spring Boot App
Annotate your entry point with `@SpringBootApplication` and run it:

```java
package com.example;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class ExampleApplication {

    public static void main(String[] args) {
        SpringApplication.run(ExampleApplication.class, args);
    }
}
```

---

## Overriding the Defaults

Every bean the starter contributes steps aside as soon as you define your own, so you can take over
as much or as little as you need:

| Bean | Steps aside when | Define your own to |
|---|---|---|
| `webApplication` | any `WebApplication` bean exists | use your own Wicket application (the usual case — see the Quickstart) |
| `springComponentInjectorRegistrar` | any `SpringComponentInjector` bean exists | control how Spring injection is wired |
| `wicketFilterRegistration` | a `FilterRegistrationBean<WicketFilter>` or a plain `WicketFilter` bean exists | control every detail of the filter registration (for path, name and order, the `wicket.filter-*` properties are enough) |

Overriding the filter registration does **not** cost you Spring injection: the injector is bound to
the `WebApplication` rather than to the filter, so `@SpringBean` keeps working in your pages either
way.

### Migrating an existing Wicket + Spring application

Applications that wire Wicket and Spring by hand usually register the injector themselves, along
these lines:

```java
@Override
protected void init() {
    super.init();
    getComponentInstantiationListeners().add(new SpringComponentInjector(this));
}
```

Keeping that line as well as the starter's registration would register two injectors. Either drop
it and let the starter do it, or, if you want to keep control of the wiring, declare your own
`SpringComponentInjector` bean so the starter steps aside.

---

## Configuration Properties

The following properties can be configured in your `application.properties` or `application.yml` file:

| Property | Default Value | Description |
|---|---|---|
| `wicket.enabled` | `true` | Set to `false` to switch the auto-configuration off entirely. |
| `wicket.filter-path` | `/*` | URL mapping pattern for the Wicket filter. |
| `wicket.filter-name` | `wicket-filter` | The name of the registered Wicket servlet filter, which also names the Wicket application. While another Wicket application in the same JVM holds it, `-2`, `-3`, … is added (see [Tests that start a servlet container](#tests-that-start-a-servlet-container)). |
| `wicket.filter-order` | `Ordered.LOWEST_PRECEDENCE` | Position of the Wicket filter in the servlet filter chain; lower values run earlier. |
| `wicket.configuration` | `DEVELOPMENT` | The configuration type: `DEVELOPMENT` or `DEPLOYMENT`. |
| `wicket.dispatcher-types` | `REQUEST` | Dispatcher types the Wicket filter takes; add `ERROR` for Wicket error pages (see [Error pages](#error-pages)). |
| `wicket.exception-statuses.enabled` | `true` | Answers exceptions that carry an HTTP status with that status (see [Refusals and missing records](#refusals-and-missing-records)). |
| `wicket.security.enabled` | `true` | With Spring Security on the classpath, fits Wicket to it (see [Using Spring Security](#using-spring-security)). |
| `wicket.security.public-resources` | `true` | With Spring Security, lets everyone load the files packaged with Wicket and your components. |

For example:
```properties
wicket.configuration=DEPLOYMENT
wicket.filter-path=/app/*
wicket.filter-name=my-custom-wicket-filter
```

By default the Wicket filter runs last, after every other filter, including Spring Security's
filter chain (order `-100`). That is usually what you want, since security decisions are made before
Wicket renders anything. Set `wicket.filter-order` if another filter of yours has to run after
Wicket instead.

---

## Going to Production

Like Wicket itself, the starter runs in `DEVELOPMENT` mode unless told otherwise, and says so with a
banner in the log on every start. That mode is meant for your machine only: it reloads changed
markup, leaves `wicket:id` attributes in the rendered HTML, enables the Ajax debug window, serves
unminified JavaScript and renders exception pages with full stack traces.

Switch to `DEPLOYMENT` wherever the application actually runs. A Spring profile keeps the setting
next to the rest of your production configuration, in `application-prod.properties`:

```properties
wicket.configuration=DEPLOYMENT
```

activated with `--spring.profiles.active=prod` (or `SPRING_PROFILES_ACTIVE=prod`). Without a
profile, setting the environment variable `WICKET_CONFIGURATION=DEPLOYMENT` does the same.

---

## Testing

### Testing pages with WicketTester

With the [test starter](#dependency-configuration) on the test classpath, annotate the test class
with `@WicketTest` and declare a `WicketTester` parameter:

```java
@WicketTest
class HomePageTest {

    @Test
    void greetsTheVisitor(WicketTester tester) {
        tester.startPage(HomePage.class);

        tester.assertLabel("message", "Hello from Spring, Wicket!");
    }
}
```

`@WicketTest` starts your Spring Boot application like `@SpringBootTest`, without a servlet
container. Every test gets a new `WicketTester` running a new instance of your `WebApplication`,
created by Spring, so `@SpringBean` fields in pages are injected exactly as in the running
application. `@BeforeEach`, `@Test` and `@AfterEach` methods of one test share that tester, and it is
destroyed when the test ends. Use `@WicketTest` instead of `@SpringBootTest`; its `properties` and
`classes` work the same. To keep a `@SpringBootTest` with other settings, add
`@ExtendWith(WicketTesterExtension.class)` to it instead.

### Finding components by what they are

To find components by type, `wicket:id`, label or the row of a list instead of by paths such as
`"orders:1:status"`, add [wicket-testkit](https://github.com/danielbartl/wicket-testkit) 0.5.0 in
test scope. The test starter 0.3.x brought it; from 0.4.0 on it doesn't.

### Tests that start a servlet container

Wicket keeps its applications in a JVM-wide registry, by the filter's name, and Spring keeps test
contexts cached for the lifetime of the JVM. While another context in the same JVM holds the name,
the starter therefore adds a suffix (`wicket-filter-2`, `wicket-filter-3`, …) and logs it, so tests
that each start a real servlet container with a context of their own run side by side:

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MyIntegrationTest {
    // ...
}
```

With one context per JVM, as in production and across DevTools restarts, the filter keeps the
configured name. It has to: the name also names the Wicket session's attributes in the HTTP session
and the page store's folder, so it must be the same from one run to the next and on every node of a
cluster. An application that registers its own `WicketFilter` names it itself.

Tests that do not start a container (the default `MOCK` web environment) are unaffected, because the
filter is never initialised.

---

## Using it from your own Spring Initializr

The starter is not listed on start.spring.io. [start.fullstack4j.dev](https://start.fullstack4j.dev)
is a fork of it that offers Apache Wicket next to everything start.spring.io has, and adds the test
starter to every Wicket project:

```bash
curl https://start.fullstack4j.dev/starter.zip -o shop.zip \
     -d dependencies=wicket -d javaVersion=25 \
     -d groupId=com.acme -d artifactId=shop -d name=shop -d packageName=com.acme.shop
unzip shop.zip
```

[Spring Initializr](https://github.com/spring-io/initializr) is open source, so an instance of your
own (for a team, or for a training) can offer the starter too. IntelliJ IDEA and the Spring Boot CLI
both accept a custom Initializr URL, so generating a Wicket project then works exactly like generating
any other.

### The Initializr entry

The dependency is added to the Initializr's `application.yml`. Spring Boot's BOM does not manage
this starter, so the entry has to say which starter version goes with which Spring Boot line;
otherwise the generated build has no version for the dependency and does not resolve.

```yaml
initializr:
  dependencies:
    - name: Web
      content:
        - name: Apache Wicket
          id: wicket
          description: Build component-oriented, server-side web applications with Apache Wicket.
          groupId: dev.jbaby
          artifactId: wicket-spring-boot-starter
          compatibilityRange: "[4.0.0,4.3.0-M1)"
          mappings:
            - compatibilityRange: "[4.0.0,4.3.0-M1)"
              version: 0.4.0
          links:
            - rel: reference
              href: https://github.com/danielbartl/wicket-spring-boot-starter
            - rel: guide
              href: https://wicket.apache.org/start/quickstart.html
```

- `compatibilityRange` is always bounded above. When a new Spring Boot line appears, it is only
  opened up once the integration test above passes against it, so that Initializr never offers a
  combination that has not been tested.
- Each `mappings` entry pins the starter release for a Spring Boot range. When a starter release
  drops or adds a Spring Boot line, split the range into several mappings.
- `version` must be a release available on Maven Central, never a snapshot.

The Initializr's `application.yml` can't add a second dependency for one entry, so the test starter
comes from a small build customizer, the same way start.spring.io adds
`mybatis-spring-boot-starter-test` for MyBatis. It adds the test starter at the version the `wicket`
entry resolved to:

```java
class WicketTestBuildCustomizer implements BuildCustomizer<Build> {

    @Override
    public void customize(Build build) {
        Dependency wicket = build.dependencies().get("wicket");
        build.dependencies().add("wicket-test",
                Dependency.withCoordinates(wicket.getGroupId(), wicket.getArtifactId() + "-test")
                    .version(wicket.getVersion())
                    .scope(DependencyScope.TEST_COMPILE));
    }
}
```

Register it as a bean with `@ConditionalOnRequestedDependency("wicket")` in a
`@ProjectGenerationConfiguration`. start.fullstack4j.dev does exactly that, in
[`WicketTestBuildCustomizer`](https://github.com/danielbartl/fullstack4j-start/blob/main/start-site/src/main/java/io/spring/start/site/extension/dependency/wicket/WicketTestBuildCustomizer.java).

---

## Further Reading

- [Apache Wicket documentation](https://wicket.apache.org/) — writing pages, components and markup.
- [WicketStuff](https://github.com/wicketstuff/core/wiki) — community components and integrations for
  Wicket, which work with this starter like any other Wicket library.
- [API documentation](https://www.javadoc.io/doc/dev.jbaby/wicket-spring-boot-starter) — the
  starter's own Javadoc, published per release.

---

## Building and Releasing

`mvn verify` builds the starters, runs their tests and the integration tests under their `src/it`. Build with
JDK 21 to 26, for the reasons given in the [Compatibility Matrix](#compatibility-matrix).

Releases go to Maven Central through the Central Portal, from the Release workflow. Pushing a tag
releases the version it names, while `main` stays on the next `-SNAPSHOT`:

1. Update the version in the README's dependency snippets (the starter and the test starter),
   compatibility matrix and Initializr entry, and in the project page (`docs/index.html`), then
   commit.
2. Tag and push:
   ```bash
   git tag vX.Y.Z
   git push origin vX.Y.Z
   ```
3. Once the release is on Maven Central, move `main` to the next development version:
   ```bash
   mvn versions:set -DnewVersion=X.Y+1.0-SNAPSHOT -DgenerateBackupPoms=false
   ```

The workflow runs the full build, attaches sources and Javadoc, signs everything with GPG, uploads
it (leaving out the examples module) and creates a GitHub Release. It needs the repository secrets
`MAVEN_CENTRAL_USERNAME` and `MAVEN_CENTRAL_PASSWORD` (a Central Portal user token), and
`GPG_PRIVATE_KEY` and `GPG_PASSPHRASE`. To review a release in the Central Portal before it goes
public, set the repository variable `CENTRAL_AUTO_PUBLISH` to `false`.

---

Apache Wicket, Wicket and Apache are trademarks of The Apache Software Foundation. This project is
not affiliated with or endorsed by the ASF.
