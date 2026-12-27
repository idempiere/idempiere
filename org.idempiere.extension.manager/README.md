# iDempiere Extension Manager

**Summary:** A core infrastructure component introduced to simplify the lifecycle management of iDempiere extensions. It provides a centralized service to discover, validate, install, and update OSGi-based plugins and database extensions directly within the iDempiere environment.

## 🚀 Features

* **Centralized Registry:** Tracks all installed extensions and their current versions.
* **Dependency Resolution:** Automatically validates requirements and dependencies (like REST API or core modules) before installation.
* **Bundle Lifecycle Control:** Provides services to start, stop, and refresh extension bundles dynamically.
* **Metadata Integration:** Parses and processes `metadata.json` and `info.md` files to provide a rich UI experience for administrators.
* **Secure Downloads:** Retrieves artifacts from remote repositories and enforces mandatory SHA-256 verification before OSGi bundle installation.
* **OSGi Console & Startup Provisioning:** Manage extensions interactively from the Equinox OSGi console (`extlist`, `extinfo`, `extinstall`, `extupdate`, `extenable`, `extdisable`, `extuninstall`) or declaratively on server startup via `IDEMPIERE_INSTALL_EXTENSIONS`.

## 📦 Database Changes

* **New Metadata Tables:** Introduces tables to store extension definitions, such as `AD_Extension`, and `AD_ExtensionEntity`.
* **System Config:**
    * `IDEMPIERE_EXTENSION_REPOSITORY`: Extension repository URL pointing to a compatible `index.json`.
    * `IDEMPIERE_INSTALL_EXTENSIONS`: Optional comma-separated list of extensions to install or update in dependency order on server startup (e.g. `com.example.extA,com.example.extB:1.2.0`, or direct `http(s)://` / `file:` metadata URLs; `file:` URLs require a `file:` repository).
    * `IDEMPIERE_INSTALL_EXTENSIONS_FAIL_FAST`: Optional (`true`/`false`, default `true`). When `true`, startup extension provisioning runs synchronously on `SERVER_START` and aborts server boot on the first resolution, dependency-cycle, or installation error. Set to `false` to run asynchronously and log failures without blocking startup.

## 🛠 Usage & Configuration

* **Configuration:**
    1. Configure `IDEMPIERE_EXTENSION_REPOSITORY` (JVM property or environment variable) to point to a compatible metadata repository.
    2. Access via the **Extension Management** form, the **Extension Registry** window, or the OSGi console commands.
* **OSGi Console Commands:**
    * `extlist [repo|installed]` — List repository or installed extensions.
    * `extinfo <id>` — Show details, state, dependencies, and bundles for an extension.
    * `extinstall <id> [version]` — Install an extension from the configured repository (updates if a newer version is requested; reinstalls/upgrades if currently disabled).
    * `extinstall <metadataUrl>` — Install directly from an explicit `http(s)://` (or `file:` when using a `file:` repository) `metadata.json` URL.
    * `extupdate <id> [version]` — Update an installed extension to the latest or specified version.
    * `extenable <id>` / `extdisable <id>` — Enable or disable an installed extension.
    * `extuninstall <id>` — Uninstall an extension.
* **Installation & Integrity:** Every downloadable bundle entry in `metadata.json` (with `downloadUrl`) must declare a valid 64-character hex `sha256` hash, which is verified before OSGi bundle installation.
* **Updates:** The manager checks for newer versions based on the semantic versioning defined in the extension's `metadata.json`.
