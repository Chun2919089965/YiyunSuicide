# YiyunSuicide 2.0.0

<img src="icon.svg" alt="YiyunSuicide" width="96">

逸云庄工作室 · CHL_chun

[查看更新日志](CHANGELOG.md)

面向 Paper 1.20.1+ 和 Folia 的玩家自杀插件。玩家用 `/killme effects` 打开聊天菜单，悬停查看说明，点击预览、选择或翻页。默认提供天雷降临、烈焰焚身、灵魂出窍、原地爆炸、虚空吞噬、樱花凋零、图腾破碎、极寒破碎、天使升华和逸云归天十种特效。

## 安装与升级

1. 使用对应服务端要求的 Java 运行环境。2.x 放弃 Spigot 和 1.20.1 以下版本，原生调用 Paper 实体、区域和全局调度器。
2. 停服，备份 `plugins/YiyunSuicide/`，移走旧版插件，将 `YiyunSuicide-2.0.0.jar` 放入 `plugins/`。如需记录自杀来源，一并安装支持该联动的逸云回溯。
3. 启动后使用 `/killme effects` 验证菜单。**请先确认已升级至 2.x**，1.1.2 可能将未知子命令当作自杀操作。

插件仅创建缺少的文件。升级时保留旧 `config.yml` 中的世界、冷却、统计及 `*-message` 配置。旧消息键优先于 `messages.yml` 的同名提示和通用广播。要使用新文件管理消息，可以把自定义文案迁入新文件，再移除对应旧键。新增设置缺省时使用内置默认值，可参照 [完整主配置](src/main/resources/config.yml) 手动添加。

## 命令与权限

`/suicide` 是 `/killme` 的别名。只有无参数命令会执行自杀，拼错命令、无效参数、预览和选择均不会执行死亡操作。

| 命令 | 作用 | 权限 |
| --- | --- | --- |
| `/killme` | 仅对自己生效 | `yiyunsuicide.killme` |
| `/killme help` | 查看帮助 | 所有人 |
| `/killme effects [页码]` | 打开聊天菜单 | `yiyunsuicide.effects` |
| `/killme select <ID>` | 保存特效选择 | `yiyunsuicide.effects` 和该特效的权限 |
| `/killme preview <ID>` | 仅自己可见，单独冷却 | `yiyunsuicide.effects` 和 `yiyunsuicide.preview` |
| `/killme random` | 每次从已解锁特效中按权重选取 | `yiyunsuicide.effects` |
| `/killme off` | 关闭个人死亡特效 | `yiyunsuicide.effects` |
| `/killme reset` | 删除偏好并跟随服务器默认设置 | `yiyunsuicide.effects` |
| `/killme reload` | 玩家或控制台重载四份配置 | `yiyunsuicide.reload`，默认 OP |

普通玩家默认可以使用基本命令、菜单和预览。`yiyunsuicide.bypass` 绕过死亡冷却，`yiyunsuicide.bypass.world` 绕过世界限制，`yiyunsuicide.effect.*` 解锁所有特效，三者默认授予 OP。默认预设中仅逸云归天需要额外的 `yiyunsuicide.effect.yiyun` 权限。

选择保存在玩家 PDC 的 `yiyunsuicide:death_effect` 字符串中，取值为 `effect:<ID>`、`random` 或 `off`。权限变更、特效下架时临时回退，原选择保留。请将玩家存档纳入备份，插件自身不会跨子服同步偏好。

## 配置

| 文件 | 主要设置 |
| --- | --- |
| [config.yml](src/main/resources/config.yml) | 世界限制、冷却、广播、特效范围与上限、预览、调试和统计 |
| [messages.yml](src/main/resources/messages.yml) | 提示及通用死亡广播列表，空消息跳过发送 |
| [effects.yml](src/main/resources/effects.yml) | 特效名称、顺序、权限、描述、动作、权重和专属广播 |
| [menu.yml](src/main/resources/menu.yml) | 菜单布局、分页、锁定项显示、按钮文字与悬停提示 |

运行时重载先读取并校验四个文件，全部成功后切换配置。失败保留原配置并记录错误。插件停用时不会重写配置。`enable-metrics` 控制 bStats，默认开启，修改后重启生效。

- 世界黑名单优先于白名单，使用服务端实际世界名。`effects.disabled-worlds` 只禁用特效和预览。默认死亡冷却 10 秒，预览 3 秒，重连保留本次运行期间尚未到期的冷却。
- `broadcast.scope` 可选 `GLOBAL`、`WORLD`、`RANGE`、`SELF`。`RANGE` 在原世界按 `radius` 方块判断。`include-self` 和 `console` 独立控制本人及控制台。关闭 `suppress-vanilla-message` 后可能同时显示原版与自定义消息。
- 自定义广播直接发送 Adventure 组件，不依赖 `bukkit.broadcast.user` 或 `BroadcastMessageEvent`。开启 `debug` 可查看死亡确认与发送日志。客户端聊天设置和其他插件仍可能过滤显示。
- 每行可使用 MiniMessage 或旧式 `&`、`§` 颜色代码。广播变量包括 `{player}`、`{displayname}`、`{world}`、`{x}`、`{y}`、`{z}`、`{effect}`、`{effect_name}`。特效的非空 `messages` 列表优先于通用广播。
- `effects.mode` 支持 `FIXED` 和 `RANDOM`。固定模式默认使用 `lightning`。随机模式只抽取可用且权重大于零的预设，无候选时跳过特效。`preview.allow-locked-effects` 控制能否预览未解锁项。

## 自定义特效

将 `aurora` 这一项合并到 `effects.yml` 已有的 `effects` 下，重载后即可在聊天菜单中找到。ID 允许 1 至 48 个小写英文字母、数字、下划线或短横线。

```yaml
effects:
  aurora:
    display-name: '<aqua>极光'
    order: 110
    weight: 5
    permission: ''
    preview: true
    description: ['<gray>光环展开，星点升起。']
    messages: ['<aqua>{player} <gray>消失在极光中。']
    actions:
      - {type: RING, particle: END_ROD, radius: 1.5, points: 24}
      - {type: SPIRAL, particle: GLOW, turns: 2, height: 3, points: 40, delay: 4, duration: 16}
      - {type: SOUND, sound: block.note_block.chime, pitch: 1.2, delay: 4}
```

`delay` 从特效开始计算，`duration` 控制形状的展开时间，单位均为游戏刻。相同时间的动作合并为一帧，播放位置固定在原死亡地点。

| 动作 | 参数与行为 |
| --- | --- |
| `PARTICLE` | `particle`、`count`、`height`、`offset-x/y/z`、`speed`，仅支持无需额外数据的粒子 |
| `RING`、`SPIRAL`、`COLUMN` | `particle`、`points`、`height`、`duration`，圆环与螺旋可设 `radius`，螺旋可设 `turns` |
| `SOUND` | `sound` 使用小写资源键，可设 `volume`、`pitch` |
| `LIGHTNING` | 使用世界视觉雷击。预览仅向本人模拟电火花和雷声。关闭 `enable-sound` 后公开雷击也改用无声粒子模拟 |

`effects.view-distance` 限制自定义粒子和音效的接收距离，原生闪电与雷声由服务端决定传播范围。需要严格限制范围时可用粒子和音效组合代替原生雷击。默认每个特效至多 20 个动作、200 个粒子、2 次雷击，最晚一帧为第 60 刻。每个雷击预留 30 个模拟粒子的预算。超过 `max-active` 时跳过新特效，已生效的死亡和广播不受影响。

## 逸云回溯联动

YiyunSuicide 可独立运行。联动需另行安装支持该功能的 YiyunTraceInquire 1.1.0（API 1.9.0），并满足回溯端的 Paper/Folia 26.1+、Java 25 环境要求。若服务器已有同名回溯插件，停服备份后替换旧包，保留原配置和数据库。启动日志出现 `已接入 YiyunSuicide 命令死亡归因` 表示接入成功。

回溯在原有 `ENTITY_KILL` 记录内保存玩家、位置、命令和本次选定的特效。随机选择保存抽中的特效，关闭时显示“无特效”。记录反映死亡时的选择，播放受到并发限制时仍保留选择结果。预览、命令被拒和已取消的死亡不会新增自杀记录。原有实体采集开关、世界和忽略规则仍然生效，命令日志和死亡掉落按回溯原配置独立采集。联动仅对安装后的死亡生效。

| 查询 | 用途 |
| --- | --- |
| `/yt 查询 动作:自杀 玩家:Steve 时间:1小时` | 查询该玩家的命令自杀 |
| `/yt lookup a:suicide p:Steve t:1h` | 同一查询的英文写法 |
| `/yt lookup source:suicide mode:killme p:Steve t:1h` | 仅查 `/killme`，换成 `mode:suicide` 可查别名 |
| `/yt lookup a:kill r:30 t:1h` | 查看附近所有击杀，包括命令自杀 |

## 开发与构建

自杀插件使用 JDK 21 和 Maven 运行 `mvn clean package`，生成 `target/YiyunSuicide-2.0.0.jar`。编译基线为 Paper API 1.20.1，`--release 17` 保留 Java 17 字节码兼容。已移除旧 `YiyunSuicideApi` 和单独的 API 包。新的 Bukkit 服务 `com.github.playersuicide.api.SuicideAudit` 只在本次 `PlayerDeathEvent` 的 `MONITOR` 回调期间供回溯读取，按事件对象匹配，调用结束即清理。

构建自杀插件无需回溯源码。如需自行构建支持联动的回溯插件，请在 YiyunTraceInquire 项目根目录使用 JDK 25 运行 `./gradlew :yiyuntraceinquire-paper:shadowJar`。
