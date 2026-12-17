# Moto Launcher (Android 15–17) — Standalone Build

Projeto independente voltado 100% para dispositivos **Motorola** (`com.motorola.launcher3`), baseado no projeto original Lawnchair, no entanto, o sub-módulo e as correções aplicadas não possuem vínculo com o repositório oficial do Lawnchair (submódulo `platform_frameworks_libs_systemui` já embutido localmente).

## Correções aplicadas (Android 17 Motorola)
1. **WMShell / `GroupedTaskInfo` + `SplitBoundsFlexible`:**
   - Implementado `com.motorola.wm.shell.shared.split.SplitBoundsFlexible` com layout `Parcel` idêntico ao Motorola Android 17.
   - `GroupedTaskInfo` lê/escreve `mSplitBoundsFlexible` em dispositivos Motorola API 37+, corrigindo `BadParcelableException` no Recentes e Split Screen.
2. **Quickstep / SystemUI Binder (`ILauncherProxy` & `ISystemUiProxy`):**
   - `ILauncherProxy`: adicionados callbacks Moto A17 (`requestNavIcon`, `requestNavTrackpadGuide`, `onTrackpadStateChanged`, `onHardwareDisplayStatusChanged`) + tratamento seguro de `invokeContextualSearch` (`tx 41`) em `TouchInteractionService.TISBinder`.
   - `ISystemUiProxy`: adicionados `onKeyEvent` (`tx 61`), `onOverviewHidden` (`tx 63`), `lockDevice` (`tx 64`) e `onNavIconClicked` (`tx 65`), mantendo `onOverviewShown` Android 17 (`tx 62`).
   - `TouchInteractionService.onInitialize`: fallback para `com.android.wm.shell.desktopmode.api.IDesktopMode`.
   - `SystemUiProxy.kt`: wrappers diretos para `IRecentTasks.cancelRecentsAnimation()` (`tx 7`), `ISplitScreen.isLeftRightSplit()` (`tx 30`) e `ISplitScreen.requestLeftRightSplit()` (`tx 31`).
   - `SplitSelectStateController`: tratamento de transações extras Moto A17 (`tx 2..7`) em `ISplitSelectListener`.
3. **Integração nativa Moto Personalize & SystemUI:**
   - Pacote final configurado no flavor `moto`: **`com.motorola.launcher3`** (`assembleLawnWithQuickstepMotoRelease`).
   - `GridCustomizationsProxy` (`com.motorola.launcher3.grid_control`): suporte a `/reload_icon`, `clear_observers`, `/get_icon_themed`, `/set_icon_themed`, `/list_options`, `/default_grid`, `get_preview`.
   - `LauncherCustomizationProvider`: permissão automática para apps de sistema da Motorola (`com.motorola.personalize`, `com.motorola.styles`, `com.motorola.launcherconfig`).
   - `LauncherProvider` (`com.motorola.launcher3.settings`): suporte aos métodos `get_home_screen_rows_columns` e `is_new_grid_support`.
   - `MotoIconPackReceiver`: sincroniza o pacote selecionado no Personalizar (inclusive ao iniciar) e atualiza os ícones após mudanças de pacote ou overlay de forma.
   - `PredictedAppsProvider`: expõe `content://com.motorola.launcher3.PredictedApps` para o Split Screen Smart Suggestions do SystemUI Motorola.

## Compilação automática via GitHub Actions
1. Crie um repositório novo no seu GitHub e envie todos os arquivos deste `.zip`.
2. Acesse a aba **Actions → Build Moto Launcher (Android 15-17)**.
3. O workflow compila automaticamente em cada `push` (ou manualmente via **Run workflow**) e gera dois artefatos prontos para download:
   - **`MotoLauncher-APK-release`**: `MotoLauncher.*.release.apk` (`com.motorola.launcher3`, compatível com QuickSwitch).
   - **`MotoLauncher-System-Module`**: `MotoLauncher-System-Module.zip` pronto para flash via **Magisk / KernelSU / APatch** com `privapp-permissions-com.motorola.launcher3.xml` e `hiddenapi-whitelist`.
4. *(Opcional)* Para assinar com sua própria chave release, adicione os Secrets no repositório: `KEYSTORE` (arquivo `.jks` em Base64), `KEYSTORE_PASSWORD`, `KEY_ALIAS` e `KEY_PASSWORD`.

