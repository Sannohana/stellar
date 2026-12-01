# 星辉 · Stellar Spells

Iron’s Spells ’n Spellbooks 的 Forge 1.20.1 附属模组。目前更新到0.3.1，提供了一个新的法术流派：星辉，并提供两种新法术和一套新装备“辉光再现之日”套装。

## 环境与依赖

| 组件 | 固定版本 |1
| --- | --- |
| Java / Gradle Wrapper | JDK 17 / Gradle 8.8 |
| Minecraft / Forge | 1.20.1 / 47.3.22 |
| ForgeGradle / 映射 | 6.0.54 / M ojang Official 1.20.1 |
| MixinGradle / Mixin 注解处理器 | 0.7.38 / 0.8.5 |

本模组使用 Forge 47.3.22 MDK 的 Wrapper。下表各模组均通过 `fg.deobf` 转为开发命名。Gradle 默认按固定的 CurseForge 文件编号下载，本地已有发行文件时可以按表中原名放入 `libs/`。该目录不随 Git 分发。四个前置的必需性来自指定版本铁魔法 JAR 的 `META-INF/mods.toml`。

| 模组 | 发行文件名 | 文件页 |
| --- | --- | --- |
| 铁魔法 | `irons_spellbooks-1.20.1-3.4.0.9.jar` | [6488484](https://www.curseforge.com/minecraft/mc-mods/irons-spells-n-spellbooks/files/6488484) |
| GeckoLib | `geckolib-forge-1.20.1-4.7.1.2.jar` | [6333474](https://www.curseforge.com/minecraft/mc-mods/geckolib/files/6333474) |
| Curios API | `curios-forge-5.12.1+1.20.1.jar` | [6238756](https://www.curseforge.com/minecraft/mc-mods/curios/files/6238756) |
| Caelus API | `caelus-forge-3.2.0+1.20.1.jar` | [5281700](https://www.curseforge.com/minecraft/mc-mods/caelus/files/5281700) |
| playerAnimator | `player-animation-lib-forge-1.0.2-rc1+1.20.jar` | [4587214](https://www.curseforge.com/minecraft/mc-mods/playeranimator/files/4587214) |