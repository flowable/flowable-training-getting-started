# Building & Running Project Artifacts

--- 
🚨🚨**Important**🚨🚨 

Follow this guide carefully, step by step, to ensure a smooth setup. No jumping ahead! 😉

----

1. **License File**  
   Copy the provided `flowable.license` file to a folder named `.flowable` in your home directory (e.g., `~/.flowable/`).

2. **Prerequisites**
   - **Java SDK:** Java 17 or newer is required for this setup.
   - **Maven Settings:** Copy the provided `settings.xml` into your `~/.m2/` directory. Example: `C:\Users\YourName\.m2\settings.xml` or `~/.m2/settings.xml` on macOS/Linux.  
   <br/>
     _If you don’t want to overwrite your current `settings.xml` or already mirror the Flowable artifacts, see the [Custom settings.xml](#optional-custom-settingsxml) section below._

3. **Build the Project**
   Sync/Reload your Maven project in your IDE (e.g., in IntelliJ, open the "Maven" panel and click the following icon):<br/>
   ![Reload](./documentation/reload.png)<br/>
   Some IDEs such as IntelliJ IDEA may do this automatically.

---

## Starting the Applications

- **IntelliJ IDEA Ultimate:** Use the provided Spring Boot configurations.  
  ![IntelliJ IDEA Ultimate](./documentation/ultimate-configurations.png)

- **IntelliJ IDEA (without Ultimate subscription, formerly known as "Community Edition"):** Use the Maven configurations. IntelliJ IDEA without an Ultimate subscription doesn’t support Spring Boot configs directly.  
  ![IntelliJ IDEA Community](./documentation/community-configuration.png)

- **Visual Studio Code:**  
  Run the applications via the provided `launch.json` or install the Spring Boot Extension Pack.  
  ![VSCode Configuration](./documentation/vscode-configurations.png)

When running, check these endpoints:
- [http://localhost:8090](http://localhost:8090) – Flowable Work
- [http://localhost:8091](http://localhost:8091) – Flowable Design
- [http://localhost:8092](http://localhost:8092) – Flowable Hub (optional): operations and administration for Work, the successor of Flowable Control. Work is set up as its cluster.
- [http://localhost:8093](http://localhost:8093) – Flyable Booking Portal (optional)
- [http://localhost:8094](http://localhost:8094) – FlowCRM REST API with Swagger UI (optional, see [FlowCRM](#flowcrm-rest-api))

> **Quick Tip:** If Flowable Work and Design are running, you’re set. Just log in with admin/test and you're good to go.

> **Windows Users:** If you see the "Command line is too long" error (common with IntelliJ IDEA), check the [Common issues](#common-issues) section.

---

## AI Features (Agents, AI Services)
Work and Design use the training's Azure OpenAI resource for Flowable's AI features. During the training you receive an
API key. Until then, the applications start with a dummy key: everything works except the AI features.

When you have the key, run the setup script in the project root and answer its two questions (your training project
from the training preparation email, e.g. `tra-0090`, and the key):

- **macOS/Linux:** `./setup-ai.sh`
- **Windows:** `setup-ai.cmd` (double-click it, or run it in a terminal)

It writes `~/.flowable/ai-training.properties` (next to your license) and checks that the key works. Then restart Work and Design.

<details>
<summary>Without the script</summary>

Create `~/.flowable/ai-training.properties` (Windows: `C:\Users\YourName\.flowable\ai-training.properties`) with:

```properties
spring.ai.openai.base-url=https://<training project>-training-resource.services.ai.azure.com/openai
spring.ai.openai.api-key=<the key you received>
```
</details>

See [Setting Up AI Features](https://documentation.flowable.com/latest/ai/ai-setup) in the Flowable documentation.

---

## User Credentials

| User                   | Role           | Login  | Password |
|------------------------|----------------|--------|----------|
| Flowable Administrator | Flowable-Admin | admin  | test     |
| User 1                 | Flowable-User  | user_1 | training |
| User 2                 | Flowable-User  | user_2 | training |

---

## Exercises and Solutions
You start every exercise on `main` or on the solution branch of the previous exercise. `main` contains everything the
exercises need (the `CardValidatorService` for GSD1a, Apache Commons CSV, the test setup in `flowable-work/src/test`,
the sample data in `exercise-data/`), but no solutions.

Each solution is on its own branch, and every branch builds on the one before it:

| Exercise | Topic | Solution branch | What the solution adds |
|---|---|---|---|
| GSD0 | Order Summary Script Task | `gsd-0` | `example-apps/GSD0.zip` |
| GSD1 | Airport Service | `gsd-1` | `airport/*`, `rest/airport/AirportResource` |
| GSD1a | Credit Card Verification | `gsd-1a` | `card/FlowableCreditCardService`, `example-apps/GSD1a.zip` |
| GSD2a | Credit Card Verification (Service Registry) | `gsd-2a` | `validateCreditCard`, `example-apps/GSD2a.zip` |
| GSD4 | Greeting Service (Service Registry Script) | `gsd-4` | `example-apps/GSD4.zip` |
| GSD5 | REST API | `gsd-5` | `solution-rest-calls/GSD5.http` |
| GSD6 | Flight Booking Service | `gsd-6` | `rest/booking/*`, `service/booking/*`, `example-apps/GSD6.zip` |
| GSD7 | Passenger Check-In Process | `gsd-7` | `service/passenger/PassengerCheckInService`, `example-apps/GSD7.zip` |
| GSD8 | Flight Task Manager | `gsd-8` | `rest/tasks/*`, `service/tasks/FlightTaskManager` |
| GSD9 | CSV Generation Service | `gsd-9` | `service/report/*`, `rest/report/*`, `solution-rest-calls/GSD9.http` |
| GSD10 | Testing Setup | `gsd-10` | `CreditCardTest`, `test-processes/credit-card.bpmn20.xml` |
| GSD11 | Test the process | `gsd-11` | the full credit card process and its tests |

To see exactly what one solution changes, compare it with the previous branch, for example `git diff gsd-1a gsd-2a`.

The `example-apps/GSD*.zip` files are Flowable Design exports. To try a solution, import its zip in Flowable Design
and publish the app. Their model keys are unique, so you can import all of them
into the same workspace.

### Flowable AI exercises (AI1 to AI5)
The AI exercises are built in Flowable Design only. They need Work and Design with the AI setup above, and FlowCRM
running. Start AI1 from the skeleton app on `main`; every later exercise starts from the solution of the one before.

| Exercise | Topic | Start from | Solution branch | Solution app |
|---|---|---|---|---|
| AI1 | Utility agents | `example-apps/FAI-Skeleton.zip` (`main`) | `fai-1` | `example-apps/FAI1.zip` |
| AI2 | Orchestrator agents | `example-apps/FAI1.zip` | `fai-2` | `example-apps/FAI2.zip` |
| AI3 | Document agents | `example-apps/FAI2.zip` | `fai-3` | `example-apps/FAI3.zip` |
| AI4 | Knowledge bases | `example-apps/FAI3.zip` | `fai-4` | `example-apps/FAI4.zip` |
| AI5 | Governance | `example-apps/FAI4.zip` | `fai-5` | `example-apps/FAI5.zip` |

Like the GSD apps, each zip has its own model keys, so they can share one workspace.

---

# Optional Additional Information

_(You can skip this section if you’re in a hurry.)_

## Optional: Custom settings.xml
Many organizations use a custom `settings.xml` file for Maven and may already have the Flowable artifacts in their repository. In that case, you don't need to overwrite the settings or do anything.

If your organization does not (yet) mirror the Flowable artifacts and you prefer not to overwrite your own `settings.xml`, copy your username (e.g. tra-0090-bot) and password into the `settings-flowable.xml` located in the project root.
> **Warning:** Storing passwords in plain text isn’t recommended. See [Maven's guide on password encryption](https://maven.apache.org/guides/mini/guide-encryption.html).

Build using:
```sh
mvn -s settings-flowable.xml clean package
```

## Optional: Running Flowable with a Database & Elasticsearch

For a more production-ready setup, use a dedicated Postgres and Elasticsearch setup instead of the default H2 database.

1. **Activate Profiles:**  
   Enable the `postgres` and `elastic` profiles:
   ```sh
   spring.profiles.active=postgres,elastic
   ```

2. **Docker Setup:**  
   The simplest way to set up the necessary services is with Docker:
   ```sh
   cd ./docker/
   docker compose up
   ```

3. **Recreating Containers:**
   - To stop and remove containers:
     ```sh
     cd ./docker
     docker compose down
     ```
   - To remove Docker volumes (data persistence for the database and Elasticsearch), run:
     ```sh
     cd ./docker
     docker compose down -v
     ```
     **WARNING:** This deletes all stored data.

## Custom Components
Developing and uploading custom form components (such as the Credit Card widget) requires additional frontend tooling.
If you are attending a backend-focused training, you do not need to do any of this.

Setup is covered in two separate guides:

1. **[Frontend Environment Setup](./documentation/custom-components-setup.md)**  
   Install Node, Yarn, the Flowable CLI, and authenticate against Artifactory and your local Flowable Design instance.

2. **[Creating a Component](./documentation/custom-components-development.md)**  
   Initialise a component library, scaffold the Credit Card component, run the live-reload dev server, and publish.


## Email (FlowMail)
Work has a built-in dummy mail server and a **Mail** page: mails sent by your models land there, and Email Inbound
Channels with a `trainingmail://` URL read from it. See **[Email Channels](./documentation/email-channels.md)**.

## FlowCRM REST API
`flowcrm` is a small Spring Boot app without authentication that plays the Flyable CRM: customers, airports, tickets,
payment, flights and boarding passes. Use it as an external system to call from your Flowable models.

Start it from your IDE (`FlowCrmApplication`) or from the project root:
```sh
./mvnw -pl flowcrm spring-boot:run
```
Then open [http://localhost:8094](http://localhost:8094) for the Swagger UI. The OpenAPI specification is at
[http://localhost:8094/v3/api-docs](http://localhost:8094/v3/api-docs).

- The data lives in an in-memory H2 database and is reset on every start (or with `POST /api/admin/reset-data`).
- Test cards: `4111 1111 1111 1111` succeeds; `5105105105105100` and `4012888888881881` are rejected as fraud.
- `GET /api/customers/is-blacklisted` is deliberately slow (4 seconds), to practice asynchronous service tasks.
  Change it with `flowcrm.customer-validation-latency-ms` in `flowcrm/src/main/resources/application.properties`.

## Common Issues

### Command Line is Too Long (Windows)
If you see the error “Command line is too long” in IntelliJ IDEA on Windows, click the **Shorten Command Line** button at the bottom left or update the "Shorten commandline" option in the Spring Boot run configuration.

### npm install Problems
Running `mvn install` may trigger the Flyable Booking Portal to install frontend dependencies. In most cases, this isn’t necessary since the project auto-builds on import. Check the optional details if you need to run it manually.