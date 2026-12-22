# Third-party notices

Cipracon is a fork of [Octocon](https://github.com/OctoconDev/app). The application source remains subject to the original MIT licence in [LICENSE.txt](LICENSE.txt), including the original copyright notice for Octocon, LLC. This file supplements — and does not replace — the licences shipped with the project and its dependencies.

## Fonts bundled with the application

| Font | Files | Licence / notice |
|---|---|---|
| OpenDyslexic | `opendyslexic_regular.otf`, `opendyslexic_bold.otf` | SIL Open Font License 1.1; see [LICENSES/OFL-1.1.txt](LICENSES/OFL-1.1.txt). Copyright and Reserved Font Name notice for Abbie Gonzalez are included there. |
| Ubuntu | `ubuntu_regular.ttf`, `ubuntu_medium.ttf` | Ubuntu Font Licence 1.0; see [LICENSES/Ubuntu-Font-Licence-1.0.txt](LICENSES/Ubuntu-Font-Licence-1.0.txt). |
| Lexie Readable | `lexiereadable_regular.ttf`, `lexiereadable_bold.ttf` | K-Type terms; see [LICENSES/LEXIE-READABLE-NOTICE.md](LICENSES/LEXIE-READABLE-NOTICE.md). Redistribution rights need confirmation; do not assume commercial redistribution is permitted. |

Font licence files are kept in this repository and must accompany distributed copies of the corresponding font software. The fonts are not relicensed under the app's MIT licence.

## Third-party software libraries

The project uses Kotlin Multiplatform, Compose Multiplatform, AndroidX, Ktor, Kamel, Decompose, Essenty, AboutLibraries, and other direct and transitive dependencies. Their individual names, resolved versions, authors, source links, and SPDX licence identifiers are listed in the generated metadata file:

`shared/src/commonMain/composeResources/files/aboutlibraries.json`

That JSON was stale at the time this notice was added (its embedded generation timestamp was 2025-03-02). Do not treat it as a current inventory until regenerated against the dependency graph for the shipped variant.

### Refresh the dependency inventory

From the repository root, run:

```bash
./gradlew :shared:exportLibraryDefinitions \
  -PaboutLibraries.outputFile=shared/src/commonMain/composeResources/files/aboutlibraries.json \
  -PaboutLibraries.exportVariant=wasmJs
```

Use the generated file from the exact variant being distributed; Android and Wasm may resolve different platform dependencies. Review the diff and commit the regenerated JSON whenever dependencies change. The project currently pins the AboutLibraries Gradle plugin in the root build script; keep its version compatible with the AboutLibraries runtime dependency.

The website build must preserve the generated `*.LICENSE.txt` files copied from the Wasm distribution. See `website/package.json`.

## Local modules

The repository also contains project modules such as `color_picker`, `krop`, `kotlix`, and the Markdown renderer modules. Their source files and any embedded assets may carry notices separate from the top-level app licence. Preserve notices in those directories when copying or modifying their code.

## Branding, artwork, and trademarks

The MIT licence covers the licensed source code; it does not automatically grant rights to third-party names, logos, trademarks, screenshots, or artwork. New Cipracon artwork should be original or used with documented permission. Octocon names and marks remain subject to their respective owners' rights.

## Scope

This notice is a maintenance aid, not a legal opinion. A dependency report does not replace checking the actual licence texts and obligations for the exact binaries and assets included in each release.
