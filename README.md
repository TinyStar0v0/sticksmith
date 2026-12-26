<p align="center">
  <img src="docs/logo-4x.png" width="144" alt="Sticksmith">
</p>

# Sticksmith

超多便携工具！本模组是原模组（OfekN_ 作品 [Crafting on a Stick](https://github.com/OfekN-mods/crafting-on-a-stick)）的非官方 Fabric 移植，但提供了更多工具。

把工作台、铁砧、熔炉、酿造台、箱子缩到一根木棍上，随身带着走 —— 右键直接开界面，不用先找地方放方块。V 键轮盘切换，能塞进饰品槽。

`MC 1.21.1` · `Fabric Loader ≥ 0.16` · `Java 21` · `GPL-3.0-or-later`

## 有什么

**设备** — 工作台、织布机、砂轮、制图台、切石机、锻造台、铁砧（完好 / 开裂 / 损坏三档）、酿造台、熔炉、高炉、烟熏炉。

**箱子** — 原版箱子；末影箱（和世界里所有末影箱共享同一份存储，随玩家存档）。

**垃圾桶** — 右键开一个箱子页面，关掉界面时里面的东西直接销毁，不记录、不落盘。

**抓取器** — 把已经放下的设备连内容一起收回手上，进度也带着走（炉子的燃烧时间、酿造台的酿造进度都不丢）。耐久 5。

炉子烧着的时候拿去打人自带火焰附加 —— 不是给它附魔，就是那个意思。工作时 tooltip 会多一行红字「好烫！」。

## 模组联动

装了才注册，没装就完全不存在，不会刷报错。界面和贴图都直接复用对方原生的，没有自绘。

| 模组 | 加了什么 |
| --- | --- |
| [Iron Chests](https://modrinth.com/mod/iron-chests) 2.0.4 | 8 档便携箱子 |
| [AvaritiaNeo](https://modrinth.com/mod/avaritianeo) 1.1.7 | 便携终极工作台（9×9）、便携无尽箱子（保留超大堆叠） |

饰品槽同时支持 [Trinkets](https://modrinth.com/mod/trinkets) 3.10 与 [Accessories](https://modrinth.com/mod/accessories) 1.1.0-beta.54。

## 构建

需要 JDK 21。第三方 mod 的 jar 不入库，先自己放进 `libs/`：

```
libs/AvaritiaNeo-Fabric-1.21.1-1.1.7.jar
libs/cardinal-components-base-6.1.0.jar
libs/cardinal-components-entity-6.1.0.jar
```

然后

```bash
./gradlew build
```

产物在 `build/libs/sticksmith-<version>.jar`。想在本机试跑，把要联动的 mod 丢进 `run/mods/` 再 `./gradlew runClient`。

## 许可

GPL-3.0-or-later，见 [LICENSE](LICENSE)。上游署名与来源说明见 [NOTICE](NOTICE)。
AvaritiaNeo 的贴图素材按其 `CC0-1.0` 授权复用。

Minecraft: Java Edition 是 Mojang Studios / Microsoft 的商标。本项目与 Mojang 无关，也未获其认可。
