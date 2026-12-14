package dev.asia.client.ui;

import dev.asia.client.armorstatus.ArmorStatusHud;
import dev.asia.client.hud.AsiaHud;
import dev.asia.client.attackindicator.AttackIndicatorSettings;
import dev.asia.client.betterchat.BetterChat;
import dev.asia.client.confirmedhit.ConfirmedHit;
import dev.asia.client.particlechanger.ParticleChanger;
import dev.asia.client.crosshair.CrosshairSettings;
import dev.asia.client.itemcounter.ItemCounterHud;
import dev.asia.client.itemscale.ArtifactDropScale;
import dev.asia.client.itemscale.DropItemScale;
import dev.asia.client.module.ClientModule;
import dev.asia.client.module.ClientSetting;
import dev.asia.client.module.ModuleCategory;
import dev.asia.client.sprint.Sprint;

import java.util.Locale;
import java.util.Map;

import static dev.asia.client.blockhighlight.BlockHighlightSettings.MODULE_ID;
import static java.util.Map.entry;

public final class PvpGuiText {
    private static final Map<String, String> CHAT_SETTING_NAMES = Map.ofEntries(
        entry("Smooth Animation", "平滑聊天"),
        entry("Smooth Chat Speed", "聊天动画速度"),
        entry("Hide Chat", "隐藏聊天消息"),
        entry("Hide Profane Messages", "隐藏含粗俗词汇的消息"),
        entry("Width", "聊天宽度"),
        entry("Scale", "聊天缩放"),
        entry("History", "聊天记录与长度"),
        entry("Unlimited Chat History", "扩展聊天记录"),
        entry("Keep Chat on Disconnect", "跨服务器保留聊天记录"),
        entry("Modern Chat Length on Hypixel", "Hypixel 现代聊天长度"),
        entry("Long Chat in Singleplayer", "单人世界长消息"),
        entry("Message Stacking", "消息合并"),
        entry("Stack Duplicate Messages", "合并重复消息"),
        entry("Time-Based Stacking", "按时间合并"),
        entry("Stacking Window", "合并时间窗口（秒）"),
        entry("Ignore Blank Messages", "跳过空白消息"),
        entry("Ignore Line Breaks", "跳过分隔线"),
        entry("Chat Appearance", "聊天外观"),
        entry("Raise Chat", "上移聊天栏"),
        entry("Chat Text Shadow", "聊天文字阴影"),
        entry("Chat Background Opacity", "聊天背景不透明度"),
        entry("Input Background Opacity", "输入栏背景不透明度"),
        entry("Player Heads", "玩家头像"),
        entry("Chat Heads", "显示聊天头像"),
        entry("Find Unknown Player Skins", "查询列表外玩家的皮肤"),
        entry("Render Position", "头像位置"),
        entry("Sender Detection", "发送者识别方式"),
        entry("Smart Heuristics", "智能识别发送者"),
        entry("System Messages", "识别系统消息"),
        entry("Offset Non Player Text", "为其他消息预留头像位置"),
        entry("Hat", "显示皮肤帽子层"),
        entry("3D Amount", "帽子层立体深度"),
        entry("Right Padding", "头像右侧间距"),
        entry("Shadow", "头像阴影"),
        entry("Emoji", "表情"),
        entry("Chat Emoji", "聊天表情"),
        entry("Unicode Emoji Only", "使用原版 Unicode 表情"),
        entry("Convert Incoming Shortcodes", "转换收到的表情短码"),
        entry("Send Emoji as Shortcodes", "使用短码发送表情"),
        entry("Copy Messages", "复制消息"),
        entry("Copy Chat", "复制聊天消息"),
        entry("Right Click to Copy", "右键复制"),
        entry("Image Previews", "图片预览"),
        entry("Hover Image Preview", "悬停预览图片"),
        entry("Minimum Image Size", "最小预览尺寸（%）"),
        entry("Maximum Image Size", "最大预览尺寸（%）"),
        entry("Shift to Expand Images", "按住 Shift 展开图片"),
        entry("Name Style", "提及名称样式"),
        entry("Highlight Name Color", "提及名称颜色"),
        entry("Bold Names", "名称粗体"),
        entry("Italic Names", "名称斜体"),
        entry("Underline Names", "名称下划线"),
        entry("Strikethrough Names", "名称删除线"),
        entry("Obfuscate Names", "名称乱码效果"),
        entry("Timestamps", "时间戳"),
        entry("Chat Timestamps", "显示聊天时间戳"),
        entry("Timestamp Color", "时间戳颜色"),
        entry("Timestamp Bracket Color", "方括号颜色"),
        entry("Italic Timestamps", "时间戳斜体"),
        entry("Bold Timestamps", "时间戳粗体"),
        entry("12-Hour Clock", "12 小时制"),
        entry("Show AM/PM", "显示 AM/PM"),
        entry("Show Seconds", "显示秒数"),
        entry("Show Brackets", "显示方括号"),
        entry("Mentions", "提及提醒"),
        entry("Highlight Mentions", "高亮对我的提及"),
        entry("Chat Ping Sound", "提及提示音"),
        entry("Exact Name Match", "仅匹配完整用户名")
    );

    private static final Map<String, String> SETTING_NAMES = Map.ofEntries(
        entry("Player Limit", "显示人数"),
        entry("Kill Count Color", "击杀数颜色"),
        entry("Track only after mining phase", "仅采矿阶段后计数"),
        entry(AsiaHud.CACHING_SETTING, "HUD 缓存"),
        entry("Always Enchant Strikes", "始终显示锋利粒子"),
        entry("Hide First Person Particles", "隐藏第一人称粒子"),
        entry("Hide Block Break Particles", "隐藏方块破坏粒子"),
        entry("Hide All Particles", "隐藏所有粒子"),
        entry("Particle Multiplier", "粒子数量倍率"),
        entry("Hide Particle", "隐藏粒子"),
        entry("Overlay Color", "自定义粒子颜色"),
        entry("Particle Color", "粒子颜色"),
        entry("Enable All", "全部启用"),
        entry("Disable All", "全部禁用"),
        entry("Apply Color to All", "将颜色应用到全部粒子"),
        entry("Blood", "血液粒子"),
        entry("Player Blood Particles", "玩家血液粒子"),
        entry("Entity Blood Particles", "生物血液粒子"),
        entry("Self Blood Particles", "自身血液粒子"),
        entry("Play Blood Sound", "播放血液音效"),
        entry(ConfirmedHit.ENABLE_HITREG, "启用命中反馈"),
        entry(ConfirmedHit.HITREG_DELAY, "反馈延迟（毫秒）"),
        entry("Vanilla Font", "原版字体"),
        entry("Hide Zero", "隐藏数量为零的物品"),
        entry("Number Only", "纯数字"),
        entry("Reverse Order", "距离单位在前"),
        entry("Reach Text", "距离文字"),
        entry("Reach Box", "背景和边框"),
        entry("Brackets", "显示方括号"),
        entry("Bracket Color", "方括号颜色"),
        entry("Static Background Width", "固定背景宽度"),
        entry("Static Background Height", "固定背景高度"),
        entry("Background Width", "背景宽度"),
        entry("Background Height", "背景高度"),
        entry("Border", "边框"),
        entry("Border Thickness", "边框粗细"),
        entry("Border Color", "边框颜色"),
        entry("Background Color", "背景颜色"),
        entry("Toggle Zoom", "开关缩放"),
        entry("Smooth Zoom In/Out", "平滑缩放"),
        entry("Scroll to Zoom", "滚轮缩放"),
        entry("Zoom Level", "缩放等级"),
        entry("Zoomed Sensitivity", "缩放后摄像机灵敏度"),
        entry("Scroll Zoom Speed", "滚轮缩放速度"),
        entry("Number Position", "数字位置"),
        entry("Opacity", "背景不透明度"),
        entry("Color", "颜色"),
        entry("Separate Colors", "按伤害类型分别配色"),
        entry("Damage Types", "伤害类型"),
        entry("Melee", "近战"),
        entry("Mace", "重锤"),
        entry("Ranged", "远程"),
        entry("Explosion", "爆炸"),
        entry("Magic", "魔法"),
        entry("Critical", "暴击"),
        entry("Fade", "颜色渐隐"),
        entry("Armor Tint", "盔甲变色"),
        entry("Fade Duration", "渐隐时长"),
        entry("Fade Death", "死亡时渐隐"),
        entry("Hide with HUD", "随 HUD 隐藏"),
        entry("Hide NPCs", "隐藏 NPC 边框"),
        entry("Thin with Distance", "远处线条自动变细"),
        entry("Toggled", "边框显示状态"),
        entry("Retain Toggle", "记住 F3+B 状态"),
        entry("Entity types", "按实体类型设置"),
        entry("More settings", "更多设置"),
        entry("General", "通用"),
        entry("Players", "玩家"),
        entry("Self", "自己"),
        entry("Mobs", "生物"),
        entry("Monsters", "怪物"),
        entry("Projectiles", "投射物"),
        entry("Arrows", "箭矢"),
        entry("Fireballs", "火球"),
        entry("Wither Skulls", "凋灵头颅"),
        entry("Frames", "物品展示框"),
        entry("Armor Stands", "盔甲架"),
        entry("Items", "掉落物"),
        entry("End Crystals", "末地水晶"),
        entry("XP Orbs", "经验球"),
        entry("Show", "显示条件"),
        entry("Line Style", "线条样式"),
        entry("Dash Factor", "虚线长度"),
        entry("Draw over Entity", "绘制在实体上方"),
        entry("Hover Color", "准星指向颜色"),
        entry("I Frame Color", "受伤无敌帧颜色"),
        entry("Show Grounded", "显示落地箭矢"),
        entry("Outline", "轮廓"),
        entry("Vanilla Outline", "保留原版描边"),
        entry("Primary Outline", "主描边"),
        entry("Secondary Outline", "第二层描边"),
        entry("Tertiary Outline", "第三层描边"),
        entry("Fill", "填充"),
        entry("Targets", "显示条件"),
        entry("Crystal Helper", "末地水晶放置提示"),
        entry("Draw Outline", "绘制描边"),
        entry("Draw Fill", "绘制填充"),
        entry("Primary Color", "主色"),
        entry("Secondary Color", "副色"),
        entry("Color Effects", "色彩效果"),
        entry("Primary Rainbow", "主色彩虹"),
        entry("Secondary Rainbow", "副色彩虹"),
        entry("Rainbow Speed", "彩虹变化速度"),
        entry("Rainbow Delay", "彩虹偏移时间"),
        entry("Saturation", "饱和度"),
        entry("Brightness", "亮度"),
        entry("Width", "线宽"),
        entry("Depth Test", "深度测试"),
        entry("Expansion", "外扩距离"),
        entry("Size Multiplier", "尺寸倍率"),
        entry("Faces", "面的选择"),
        entry("Shape", "形状"),
        entry("Center Cut", "中段截断"),
        entry("Corner Cut", "拐角截断"),
        entry("Inner Width", "中段线宽倍率"),
        entry("Outer Width", "两端线宽倍率"),
        entry("Smooth Movement", "平滑移动"),
        entry("Movement Speed", "移动动画速度"),
        entry("Frame Time Animation", "按实际帧间隔更新动画"),
        entry("Fade In", "淡入"),
        entry("Fade In Speed", "淡入速度"),
        entry("Fade Out", "淡出"),
        entry("Fade Out Speed", "淡出速度"),
        entry("Animate Scale", "缩放动画"),
        entry("Scale Speed", "缩放速度"),
        entry("Animate Line Width", "线宽动画"),
        entry("Line Width Speed", "线宽变化速度"),
        entry("Rotation", "旋转动画"),
        entry("Rotation Speed", "旋转速度"),
        entry("Entities", "高亮实体"),
        entry("Fluids", "高亮流体"),
        entry("Source Fluids Only", "仅高亮流体源"),
        entry("Require Fluid Item", "仅持对应物品时高亮流体"),
        entry("Show Without HUD", "隐藏 HUD 时显示"),
        entry("Show Without Interaction", "无法交互时显示"),
        entry("Connected Blocks", "合并相连方块"),
        entry("Follow Missed Targets", "失去目标后继续移动"),
        entry("Highlight Obstruction", "提示水晶放置受阻"),
        entry("Obstructed Outline Color", "受阻时描边颜色"),
        entry("Obstructed Fill Color", "受阻时填充颜色"),
        entry("Sides", "侧面填充"),
        entry("Eye Height", "眼睛高度"),
        entry("View Ray", "视线"),
        entry("Enabled", "启用"),
        entry("Thickness", "线条粗细"),
        entry("Show Nametags", "显示实体名牌"),
        entry("Show Self", "第三人称显示自己"),
        entry("Client Logo", "客户端 Logo"),
        entry("Show Bossbar", "显示 Boss 血条"),
        entry("Ping", "延迟"),
        entry("Text Shadow", "文字阴影"),
        entry("Background", "背景不透明度"),
        entry("Array", "模块列表"),
        entry("Animation", "列表动画"),
        entry("Spacing", "行间距"),
        entry("Sort", "排序方式"),
        entry("Mode", "模式"),
        entry("Bar", "装饰条"),
        entry("Position", "排列位置"),
        entry("Watermark", "水印"),
        entry("Display", "显示"),
        entry("Scoreboard", "计分板"),
        entry("Enable Custom Server IP", "启用自定义服务器ip"),
        entry("Custom Server IP Display", "自定义服务器ip显示"),
        entry("Information", "屏幕信息"),
        entry("Version", "客户端版本"),
        entry("TPS", "服务器 TPS"),
        entry("Speed", "移动速度"),
        entry("Sprint", "疾跑状态"),
        entry("Toggle Sprint", "切换疾跑"),
        entry("Toggle Sneak", "切换潜行"),
        entry("Disable Double Tap Sprint", "禁用双击前进疾跑"),
        entry("Unsneak on Flight", "起飞时取消潜行"),
        entry("Fly Boost", "飞行加速"),
        entry("Fly Boost Multiplier", "飞行加速倍率"),
        entry("Show Sprint in Flight", "飞行时显示疾跑状态"),
        entry("Show Status", "显示状态文字"),
        entry("Cords", "坐标"),
        entry("Potions", "药水效果"),
        entry("Effect Icons", "显示药效图标"),
        entry("Shadow", "阴影"),
        entry("FPS", "帧率 FPS"),
        entry("Direction", "方向"),
        entry("Pos X", "水平位置"),
        entry("Pos Y", "垂直位置"),
        entry("Palette", "配色"),
        entry("Accent", "强调色"),
        entry("Color Mode", "颜色模式"),
        entry("Color Speed", "变色速度"),
        entry("Accent 2", "强调色 2"),
        entry("Accent 3", "强调色 3"),
        entry("HUD Scale", "HUD 缩放"),
        entry("Tab Gui", "显示 Tab GUI"),
        entry("Level", "初始放大倍率"),
        entry("Scroll", "滚轮调整倍率"),
        entry("Scale", "显示缩放"),
        entry("Progress Color", "冷却进度颜色"),
        entry("Style", "指示器样式"),
        entry("Layout", "布局"),
        entry("Durability", "耐久数字"),
        entry("Durability Bar", "耐久条"),
        entry("Main Hand", "显示主手"),
        entry("Off Hand", "显示副手"),
        entry("Hide Empty Slots", "隐藏空槽位"),
        entry("Item Count", "显示物品数量"),
        entry("Smooth Animation", "消息滑入动画"),
        entry("Clear Background", "透明聊天背景"),
        entry("Render Position", "头像位置"),
        entry("Sender Detection", "发送者识别方式"),
        entry("Smart Heuristics", "智能识别发送者"),
        entry("System Messages", "识别系统消息"),
        entry("Offset Non Player Text", "为其他消息预留头像位置"),
        entry("Hat", "显示皮肤帽子层"),
        entry("3D Amount", "帽子层立体深度"),
        entry("Right Padding", "头像右侧间距"),
        entry("Interface", "界面风格"),
        entry("Language", "界面语言"),
        entry("Category Colors", "使用分类颜色"),
        entry("Left Align", "设置左对齐"),
        entry("Auto Color", "按延迟自动配色"),
        entry("Ping Bars", "同时显示连接格"),
        entry("Text Color", "固定文字颜色"),
        entry("Text Format", "文字格式"),
        entry("Icons", "显示传奇图标"),
        entry("Transparent Icons", "使用透明传奇图标"),
        entry("Predicted", "显示预测的传奇物品"),
        entry("Midas Display", "Midas 剑进度"),
        entry("Tracking", "追踪"),
        entry("Gerald Tracking", "追踪 Gerald 复制品"),
        entry("Show Distance", "显示队友距离"),
        entry("Marker Scale", "队友标记缩放"),
        entry("Height Offset", "标记高度偏移"),
        entry("Hide Distance", "近距离隐藏阈值")
    );

    private static final Map<String, String> DESCRIPTIONS = Map.ofEntries(
        entry("Night vision mode", "选择原版夜视或伽马提亮"),
        entry("Number of players shown; the final slider step shows all", "设置显示人数，最后一档显示全部"),
        entry("Text color for the Sx kill count", "设置 Sx 击杀数字的颜色"),
        entry("Ignore eliminations while the scoreboard shows the Mining Phase countdown", "计分板显示采矿阶段倒计时期间不计入击杀"),
        entry("Scale of the reach display", "整体缩放距离文字和外框。"),
        entry("Show only the distance value with a fitted box", "只显示距离数值，背景随数字大小调整。"),
        entry("Show Blocks: 2.95 instead of 2.95 blocks", "开启后显示「Blocks: 2.95」，关闭后显示「2.95 blocks」。"),
        entry("Hide the display before a hit and after it expires", "没有近期命中时隐藏距离；关闭后显示 0 格。"),
        entry("Set the number format and text appearance", "调整距离格式、颜色、阴影和括号。"),
        entry("Set the background, border, and box size", "调整背景、边框和显示框尺寸。"),
        entry("Draw a shadow behind the reach text", "为距离文字和括号添加阴影。"),
        entry("Show brackets around the reach text", "在距离文字两侧加上方括号。"),
        entry("Color of the brackets", "选择方括号的颜色。"),
        entry("Draw a background behind the reach text", "在距离文字后绘制背景。"),
        entry("Keep the box width fixed as the distance changes", "让显示框宽度保持固定，避免随数字变化。"),
        entry("Use a fixed height for the box", "将显示框高度固定为指定值。"),
        entry("Fixed box width in pixels", "设置显示框宽度，单位为像素。"),
        entry("Fixed box height in pixels", "设置显示框高度，单位为像素。"),
        entry("Draw a border around the reach display", "在显示框四周绘制边框。"),
        entry("Border thickness in pixels", "设置边框粗细，单位为像素。"),
        entry("Color of the border", "选择边框颜色。"),
        entry("Color of the background", "选择背景颜色。"),
        entry("Color of the reach text", "选择距离文字颜色。"),
        entry("Quickly pressing and releasing the key will toggle zoom", "单击按键可开关缩放"),
        entry("Add a transition when zooming in and out.", "在缩放时添加过渡动画"),
        entry("Adjust the zoom depth using Mouse Scroll Wheel", "允许使用鼠标滚轮调整缩放倍数"),
        entry("Change the initial zoom depth.", "修改默认缩放倍数"),
        entry("Change the camera sensitivity when zoomed in.", "修改缩放后摄像机视角灵敏度"),
        entry("Enable predicted hit feedback", "启用客户端预测命中反馈"),
        entry("Delay predicted hit feedback after attacking", "出手后等待多少毫秒再播放预测反馈，0 毫秒为立即播放"),
        entry("Slide new chat messages into view", "收到新消息时从下方滑入"),
        entry("Hide the background behind chat messages", "隐藏聊天消息背景"),
        entry("Chat text scale (%)", "聊天文字缩放比例（%）"),
        entry("Chat width (GUI pixels)", "聊天栏宽度，单位为界面像素"),
        entry("Use Minecraft's font for all HUD information", "所有屏幕信息统一使用原版字体；关闭后使用当前字体"),
        entry("Reuse HUD information for up to 50 ms between updates", "缓存信息栏，通常每 50 毫秒刷新一次"),
        entry("Appearance of armor and held item slots", "调整盔甲和手持物品槽位的外观"),
        entry("Arrange equipment in a row or column", "横向或纵向排列装备"),
        entry("Show remaining durability as a percentage or a number", "以百分比或数字显示剩余耐久"),
        entry("Show the durability bar on damageable items", "为有耐久度的物品显示耐久条"),
        entry("Show the item in your main hand", "在 HUD 上显示主手物品"),
        entry("Show the item in your off hand", "在 HUD 上显示副手物品"),
        entry("Skip equipment slots with no item", "跳过没有装备物品的槽位"),
        entry("Show item stack counts", "显示物品的堆叠数量"),
        entry("Default damage tint color", "实体受伤时的默认颜色与不透明度"),
        entry("Apply damage tint to equipped armor", "实体受伤时，穿戴的盔甲也会变色"),
        entry("Use a color for each damage type", "为不同伤害类型分别设置颜色"),
        entry("Damage type colors", "分别调整近战、远程等伤害的颜色"),
        entry("Melee damage color", "近战伤害的颜色"),
        entry("Mace damage color", "重锤伤害的颜色"),
        entry("Ranged damage color", "远程伤害的颜色"),
        entry("Explosion damage color", "爆炸伤害的颜色"),
        entry("Magic damage color", "魔法伤害的颜色"),
        entry("Critical hit damage color", "暴击伤害的颜色"),
        entry("Fade the damage tint", "让受伤颜色逐渐淡出"),
        entry("Fade duration in ticks", "渐隐时长，单位为游戏刻（tick）"),
        entry("Fade tint on dying entities", "实体死亡时也让受伤颜色渐隐"),
        entry("Hide hitboxes when the HUD is hidden with F1", "按 F1 隐藏 HUD 时，同时隐藏实体边框"),
        entry("Hide hitboxes for NPCs, unlisted players, displays and interactions", "隐藏 NPC、未列入 Tab 的玩家、展示实体和交互实体的边框"),
        entry("Let distant lines thin down to one screen pixel", "让远处的边框线条逐渐变细至一个屏幕像素"),
        entry("Visibility for the Toggled condition; also switched with F3+B", "选择切换式显示时的开关状态，也可用 F3+B 切换"),
        entry("Remember the F3+B toggle across restarts", "重启游戏后保留 F3+B 边框开关状态"),
        entry("Set a different hitbox style for each entity type", "单独调整玩家、怪物等实体的边框"),
        entry("Fine-tune hitbox appearance and behavior", "调整虚线、变色等细节"),
        entry("When to show these hitboxes", "设置何时显示此类实体的边框"),
        entry("Outline, eye height and view ray style", "轮廓、眼睛高度与视线的线条样式"),
        entry("Length of each dash", "每段虚线的长度"),
        entry("Draw over the owning entity while respecting blocks in the way", "在实体表面上方绘制，但仍受方块遮挡"),
        entry("Use separate colors for the entity under the crosshair", "为准星指向的实体使用单独颜色"),
        entry("Use separate colors during hurt invulnerability frames", "实体处于受伤无敌帧时使用单独颜色"),
        entry("Draw arrows embedded in blocks", "显示插在方块中的箭矢边框"),
        entry("Draw this hitbox element", "显示此边框元素"),
        entry("Normal color and opacity", "正常状态下的颜色与不透明度"),
        entry("Color when the entity is under the crosshair", "准星指向实体时的颜色"),
        entry("Color while the entity is in hurt invulnerability frames", "实体处于受伤无敌帧时的颜色"),
        entry("Line width as a multiple of vanilla's 2.5 pixels", "线宽倍率，1 倍对应原版的 2.5 像素"),
        entry("Appearance of this element", "调整此边框元素的外观"),
        entry("Keep Minecraft's block outline alongside the custom highlight", "在自定义高亮上同时显示原版方块描边"),
        entry("Main outline layer", "设置第一层描边"),
        entry("Second outline layer", "设置第二层描边"),
        entry("Third outline layer", "设置第三层描边"),
        entry("Color the faces of the target", "调整目标表面的填充颜色和范围"),
        entry("Animate highlight movement and visibility", "调整高亮移动、淡入淡出和缩放动画"),
        entry("Choose what the highlight can target", "选择要高亮的目标和显示时机"),
        entry("End crystal placement feedback", "设置末地水晶放置受阻时的显示效果"),
        entry("Draw this outline layer", "显示此层描边"),
        entry("Draw colored faces on the target", "给目标的表面填充颜色"),
        entry("First highlight color and opacity", "设置高亮主色和不透明度"),
        entry("Second highlight color and opacity", "设置高亮副色和不透明度"),
        entry("Rainbow animation for the highlight colors", "调整两种高亮颜色的彩虹动画"),
        entry("Animate the hue of the first color", "让主色循环变换色相"),
        entry("Animate the hue of the second color", "让副色循环变换色相"),
        entry("Hue animation speed", "调整色相循环速度"),
        entry("Hue offset of the secondary color in milliseconds", "副色相对主色的时间偏移，单位为毫秒"),
        entry("Rainbow color saturation", "调整彩虹颜色的饱和度"),
        entry("Rainbow color brightness", "调整彩虹颜色的亮度"),
        entry("Outline width in pixels", "描边的像素宽度"),
        entry("Control whether the highlight appears behind blocks", "设置高亮在被方块遮挡时的显示方式"),
        entry("Expand or shrink each side in blocks", "按方块长度调整每一侧的外扩或内缩距离"),
        entry("Scale the highlight around its center", "以高亮中心为基准调整大小"),
        entry("Choose which sides of the target to draw", "选择要绘制的目标表面"),
        entry("Choose the geometry used for the outline", "选择描边时使用的方块形状"),
        entry("Fraction trimmed from the middle of each edge", "从每条边的中间去掉的比例"),
        entry("Fraction trimmed from the corners of each edge", "从每条边的两端去掉的比例"),
        entry("Width multiplier around the center of each edge", "每条边中段的线宽倍率"),
        entry("Width multiplier toward the corners of each edge", "每条边两端的线宽倍率"),
        entry("Slide the highlight between targets", "切换目标时平滑移动高亮"),
        entry("How quickly the highlight reaches its target", "调整高亮移到新目标的速度"),
        entry("Calculate animation timing from individual frames", "用每两帧之间的实际时间计算动画进度"),
        entry("Fade in when a target appears", "出现目标时淡入高亮"),
        entry("How quickly the highlight appears", "调整高亮淡入的速度"),
        entry("Fade out when the target is lost", "失去目标时淡出高亮"),
        entry("How quickly the highlight disappears", "调整高亮淡出的速度"),
        entry("Grow the highlight when a target appears", "出现目标时逐步放大高亮"),
        entry("How quickly the highlight grows", "调整高亮放大的速度"),
        entry("Animate the outline width when a target appears", "出现目标时逐步加粗描边"),
        entry("How quickly the outline reaches its full width", "调整描边达到设定线宽的速度"),
        entry("Animate the highlight's rotation", "让高亮持续旋转"),
        entry("How quickly the highlight rotates", "调整高亮旋转的速度"),
        entry("Highlight targeted entities", "高亮准星指向的实体"),
        entry("Include fluids when selecting a target", "把流体纳入高亮目标"),
        entry("Limit fluid highlights to source blocks", "限制流体高亮只显示源方块"),
        entry("Only target fluids when holding an appropriate item", "持有能与流体交互的物品时才高亮流体"),
        entry("Keep the highlight visible when the HUD is hidden", "隐藏 HUD 后仍显示高亮"),
        entry("Show the highlight when normal block interaction is unavailable", "无法正常与方块交互时仍显示高亮"),
        entry("Include other parts of connected blocks such as doors and beds", "高亮门和床等由多格组成的方块"),
        entry("Continue moving the highlight as it fades after the crosshair leaves its target", "准星移开后，让高亮在淡出时继续移动"),
        entry("Mark obstructed end crystal placement", "用醒目颜色标记末地水晶放置受阻的位置"),
        entry("Outline color for obstructed end crystal placement", "末地水晶放置受阻时的描边颜色"),
        entry("Fill color for obstructed end crystal placement", "末地水晶放置受阻时的填充颜色"),
        entry("Show entity name tags", "显示实体头顶的名牌"),
        entry("Show your own name tag in third person", "在第三人称视角显示自己的名牌"),
        entry("Show the Asia logo next to your name in third person", "在第三人称视角下于自己的名牌旁显示 Asia Logo"),
        entry("Show boss health bars", "显示屏幕上方的 Boss 血条"),
        entry("Show player latency above their name", "在玩家名字上方显示延迟"),
        entry("Draw name tag text shadows", "为名牌文字添加阴影"),
        entry("Name and ping background opacity", "名字与延迟背景的不透明度"),
        entry("Array options", "屏幕模块列表设置"),
        entry("Animates array", "设置模块列表的进出动画"),
        entry("Spacing of each module", "模块列表中各行的间距"),
        entry("Background opacity", "背景不透明度，0 为完全透明"),
        entry("Enables array", "在屏幕上显示已启用的模块列表"),
        entry("Array sorting", "模块列表的排序方式"),
        entry("Array color for static and wavy modes", "静态与波动模式使用的列表颜色"),
        entry("Array color mode", "模块列表的颜色模式"),
        entry("Array bar mode", "模块列表装饰条的位置与样式"),
        entry("Array position", "从屏幕上方向下或从下方向上排列"),
        entry("Watermark options", "客户端水印设置"),
        entry("Watermark text template", "水印显示的文字模板"),
        entry("Enables watermark", "显示客户端水印"),
        entry("Watermark mode", "水印的颜色模式"),
        entry("Scoreboard options", "右侧计分板设置"),
        entry("Enable the custom scoreboard address", "启用右侧计分板的自定义服务器地址"),
        entry("Override the server address shown on the scoreboard", "替换右侧计分板显示的服务器地址，留空则显示原地址"),
        entry("HUD information", "选择屏幕上显示的信息"),
        entry("Shows client version", "显示客户端版本"),
        entry("Shows server tick rate", "显示服务器每秒游戏刻数（TPS）"),
        entry("Shows movement speed", "显示当前移动速度"),
        entry("Movement status background", "设置移动状态文字的背景"),
        entry("Press the sprint key once to toggle sprinting", "按一次疾跑键切换疾跑"),
        entry("Press the sneak key once to toggle sneaking", "按一次潜行键切换潜行"),
        entry("Disable double-tapping forward to sprint", "关闭双击前进键触发疾跑"),
        entry("Release toggled sneak when flight starts", "起飞时解除锁定的潜行状态"),
        entry("Boost creative flight while holding sprint in singleplayer", "单人创造飞行时按住疾跑键加速"),
        entry("Creative flight speed multiplier", "设置创造飞行时的加速倍率"),
        entry("Show the sprint state alongside the flight state", "在飞行文字旁显示疾跑状态"),
        entry("Show movement status in the HUD", "在 HUD 显示移动状态文字"),
        entry("Shows coordinates", "显示当前世界坐标"),
        entry("Potion list options", "药水效果列表设置"),
        entry("Shows active effects", "显示当前生效的药水效果"),
        entry("Potion display mode", "选择药水效果的显示样式"),
        entry("Shows the vanilla icon for each potion effect", "在药水效果旁显示原版图标"),
        entry("Black background opacity; 0 disables it", "黑色背景的不透明度，0 表示不显示背景"),
        entry("Shows the potion background shadow", "显示药水效果背景的阴影"),
        entry("Shows server latency", "显示与服务器的连接延迟"),
        entry("Shows frame rate", "显示每秒帧数（FPS）"),
        entry("Compass options", "方向罗盘设置"),
        entry("Shows the compass", "显示方向罗盘"),
        entry("Compass center X", "罗盘中心的水平位置"),
        entry("Compass top Y", "罗盘顶部的垂直位置"),
        entry("Shared HUD accent color", "HUD 各元素共用的强调色"),
        entry("Accent color for watermark, tab GUI, and direction", "水印、Tab GUI 与方向罗盘的强调色"),
        entry("Shared HUD and PvP GUI palette", "HUD 和 PvP GUI 共用配色"),
        entry("Sets the shared HUD and PvP GUI colors", "设置 HUD 和 PvP GUI 共用的颜色模式"),
        entry("Speed of the palette animation", "颜色循环的速度"),
        entry("Saturation of the palette colors", "配色的饱和度"),
        entry("Brightness of the palette colors", "配色的亮度"),
        entry("First custom palette color", "自定义配色的第一种颜色"),
        entry("Second custom palette color", "自定义配色的第二种颜色"),
        entry("Third custom palette color", "自定义配色的第三种颜色"),
        entry("Scale of HUD", "HUD 整体显示缩放"),
        entry("Tab gui", "显示可用方向键操作的 Tab GUI"),
        entry("Enable text shadow", "为 HUD 文字添加阴影"),
        entry("Notification display mode", "通知显示模式"),
        entry("Normal notification left edge (-1 for default)", "普通通知的左边缘位置（-1 为默认）"),
        entry("Normal notification top edge (-1 for default)", "普通通知的上边缘位置（-1 为默认）"),
        entry("Initial zoom multiplier", "按住缩放键时使用的初始放大倍率"),
        entry("Adjust zoom with the mouse wheel", "缩放时使用鼠标滚轮调整倍率"),
        entry("Horizontal position (screen per mille)", "水平位置，占屏幕宽度的千分比"),
        entry("Vertical position (screen per mille)", "垂直位置，占屏幕高度的千分比"),
        entry("Cooldown HUD scale", "物品冷却界面的缩放倍率"),
        entry("Cooldown progress color", "冷却进度的显示颜色"),
        entry("Cooldown indicator style", "冷却指示器的形状"),
        entry("Cooldown icon direction", "冷却图标的排列方向"),
        entry("Head placement", "聊天头像相对于名字或消息行的位置"),
        entry("How message senders are identified", "通过 UUID 或消息内容识别发送者"),
        entry("Prefer names near the start of a message", "优先识别消息开头附近的玩家名字"),
        entry("Detect senders in server messages", "尝试在服务器系统消息中识别发送者"),
        entry("Reserve head space on other lines", "在其他消息行中也预留头像位置"),
        entry("Draw the head shadow", "显示聊天头像的阴影"),
        entry("Draw the skin hat layer", "显示皮肤的帽子外层"),
        entry("Hat layer depth", "帽子外层的立体深度"),
        entry("Space after the head", "头像与后方文字之间的间距"),
        entry("GUI interface", "切换经典界面或新版 PvP 界面"),
        entry("GUI interface style", "切换经典界面或新版 PvP 界面"),
        entry("PvP GUI language", "新版界面的显示语言；经典界面固定使用英文"),
        entry("Language of the PvP GUI; Classic always uses English", "新版界面的显示语言；经典界面固定使用英文"),
        entry("GUI mode", "选择默认或透明背景"),
        entry("Scale of GUI", "客户端菜单的显示缩放"),
        entry("Category colors", "按模块分类使用不同颜色"),
        entry("Left align settings", "将设置名称靠左排列"),
        entry("Color ping text according to latency", "根据延迟高低自动调整文字颜色"),
        entry("Also show the vanilla connection bars", "在延迟数值旁同时显示原版连接格"),
        entry("Ping text color when Auto-Color is disabled", "关闭自动配色后使用的延迟文字颜色"),
        entry("Ping text format; %d is the latency", "延迟文字格式，%d 代表延迟数值"),
        entry("Scale of waypoint labels", "世界路标文字的缩放倍率"),
        entry("Hide items with a count of zero", "HUD 仅显示数量非零的物品"),
        entry("Place the count to the left, below, or to the right of the item", "将数量放在物品左边、下方或右边"),
        entry("Item counter background opacity in percent", "物品计数背景不透明度，0 为完全透明"),
        entry("Legendary display options", "传奇物品信息的显示设置"),
        entry("Show legendary icons", "显示传奇物品的图标"),
        entry("Use transparent legendary icons", "使用透明背景的传奇图标"),
        entry("Show predicted legendaries", "显示根据当前信息预测的传奇物品"),
        entry("Midas Sword progress display", "Midas 剑的成长进度显示方式"),
        entry("Progress display", "选择锋利估算、击杀数或关闭进度显示"),
        entry("Legendary tracking options", "传奇物品追踪设置"),
        entry("Track Gerald's copied legendary", "追踪 Gerald 复制的传奇物品"),
        entry("Show distance text above teammate markers", "在队友标记上方显示距离"),
        entry("Teammate marker size", "队友标记的缩放倍率"),
        entry("Vertical marker offset", "队友标记在垂直方向上的偏移"),
        entry("Hide teammate markers within this distance in meters", "隐藏此距离范围内的队友标记，单位为米")
    );

    private static final Map<String, String> HITBOX_CATEGORIES = Map.ofEntries(
        entry("general", "通用"), entry("players", "玩家"), entry("self", "自己"),
        entry("mobs", "生物"), entry("monsters", "怪物"), entry("projectiles", "投射物"),
        entry("arrows", "箭矢"), entry("fireballs", "火球"), entry("wither skulls", "凋灵头颅"),
        entry("frames", "物品展示框"), entry("armor stands", "盔甲架"), entry("items", "掉落物"),
        entry("end crystals", "末地水晶"), entry("xp orbs", "经验球")
    );

    private PvpGuiText() {
    }

    public static String text(boolean chinese, String zh, String en) {
        return chinese ? zh : en;
    }

    public static String moduleName(ClientModule module, boolean chinese) {
        if (!chinese) return module.name();
        return switch (module.id()) {
            case ConfirmedHit.MODULE_ID -> "命中校验";
            case ParticleChanger.MODULE_ID -> "粒子调整";
            case "hit_color" -> "受伤变色";
            case CrosshairSettings.MODULE_ID -> "自定义准心";
            case AttackIndicatorSettings.MODULE_ID -> "攻击冷却指示器";
            case "hitbox" -> "实体边框";
            case MODULE_ID -> "方块高亮";
            case "animatium" -> "防砍";
            case "night_vision" -> "夜视";
            case "nametags" -> "玩家名牌";
            case "nickname" -> "匿名昵称";
            case ArmorStatusHud.MODULE_ID -> "盔甲 HUD";
            case "hud" -> "屏幕信息";
            case "notification" -> "消息通知";
            case "reach_display" -> "攻击距离显示";
            case "zoom" -> "缩放";
            case Sprint.MODULE_ID -> "Sprint";
            case "coolite" -> "物品冷却";
            case BetterChat.MODULE_ID -> "聊天栏";
            case "clickgui" -> "界面设置";
            case "music" -> "音乐播放器";
            case "ping" -> "列表延迟";
            case ItemCounterHud.MODULE_ID -> "物品计数";
            case DropItemScale.MODULE_ID -> "掉落物大小";
            case ArtifactDropScale.MODULE_ID -> "神器掉落放大";
            case "waypoint" -> "世界路标";
            case "airdrop_locating" -> "空投定位";
            case "legendwatch" -> "传奇追踪";
            case "tab_traces" -> "击杀统计列表";
            case "teammates" -> "队友标记";
            default -> module.name();
        };
    }

    public static String moduleDescription(ClientModule module, boolean chinese) {
        if (!chinese) return module.description();
        return switch (module.id()) {
            case ConfirmedHit.MODULE_ID -> "只在命中把握较高时提前播放受击反馈";
            case ParticleChanger.MODULE_ID -> "调整粒子的大小、数量、颜色和显示";
            case "hit_color" -> "自定义受伤颜色与伤害类型配色";
            case CrosshairSettings.MODULE_ID -> "调整准心样式、敌友识别和战斗动态效果";
            case AttackIndicatorSettings.MODULE_ID -> "调整攻击冷却和物品蓄力的显示";
            case "hitbox" -> "实体轮廓、视线与眼睛高度";
            case MODULE_ID -> "自定义准星指向方块的描边、填充与动画";
            case "animatium" -> "使用物品时左键敲方块，播放旧版挥手动画";
            case "night_vision" -> "用原版夜视或伽马提亮黑暗区域";
            case "nametags" -> "调整名字、背景与延迟显示";
            case "nickname" -> "将其他玩家名字替换为匿名别名";
            case ArmorStatusHud.MODULE_ID -> "在屏幕上显示已装备的盔甲和手持物品";
            case "hud" -> "坐标、药效与屏幕信息";
            case "notification" -> "客户端通知与显示位置";
            case "reach_display" -> "在 HUD 上显示最近一次确认命中的攻击距离";
            case "zoom" -> "允许你平滑地进行缩放";
            case Sprint.MODULE_ID -> "切换疾跑、潜行并显示移动状态";
            case "coolite" -> "物品冷却进度与就绪提醒";
            case BetterChat.MODULE_ID -> "自定义聊天消息、外观和交互";
            case "clickgui" -> "语言、界面风格与显示缩放";
            case "music" -> "打开音乐播放器";
            case "ping" -> "在玩家列表中显示延迟与配色";
            case ItemCounterHud.MODULE_ID -> "在 HUD 上显示所选物品的库存数量";
            case DropItemScale.MODULE_ID -> "调整所选掉落物的显示大小";
            case ArtifactDropScale.MODULE_ID -> "统一调整所选神器掉落物的大小";
            case "waypoint" -> "为世界坐标添加命名标记";
            case "airdrop_locating" -> "检测并标记空投坐标";
            case "legendwatch" -> "在名牌中显示追踪到的传奇物品";
            case "tab_traces" -> "仅在 Solo Royale 和 Civilization Royale 对局自动显示击杀统计";
            case "teammates" -> "服务器提供的队友位置标记";
            default -> module.description();
        };
    }

    public static String categoryName(ModuleCategory category, boolean chinese) {
        if (!chinese) return category.title();
        return switch (category) {
            case COMBAT -> "战斗";
            case MOVEMENT -> "移动";
            case PLAYER -> "玩家";
            case OTHER -> "其他";
            case VISUALS -> "视觉";
        };
    }

    public static String settingName(ClientSetting setting, boolean chinese) {
        if (HitboxGuiSettings.isInheritanceSwitch(setting)) return text(chinese, "使用通用设置", "Use general settings");
        if (!chinese) return setting.name();
        if ("Display".equals(setting.name()) && setting.type() == ClientSetting.Type.STRING) return "水印文字";
        if ("Direction...".equals(setting.name())) return "方向罗盘";
        if ("Animation...".equals(setting.name())) return "高亮动画";
        return SETTING_NAMES.getOrDefault(cleanName(setting.name()), cleanName(setting.name()));
    }

    public static String settingName(ClientModule module, ClientSetting setting, boolean chinese) {
        if (chinese && "night_vision".equals(module.id()) && "Mode".equals(setting.name())) return "夜视模式";
        if (BetterChat.MODULE_ID.equals(module.id())) {
            if (chinese) return CHAT_SETTING_NAMES.getOrDefault(setting.name(), setting.name());
            if ("Width".equals(setting.name())) return "Chat width";
            if ("Scale".equals(setting.name())) return "Chat scale";
        }
        if (chinese && "reach_display".equals(module.id())) {
            return switch (setting.name()) {
                case "Hide Zero" -> "无近期命中时隐藏";
                case "Background" -> "显示背景";
                case "Text Color" -> "文字颜色";
                case "Static Background Width" -> "固定宽度";
                case "Static Background Height" -> "固定高度";
                case "Background Width" -> "显示框宽度";
                case "Background Height" -> "显示框高度";
                default -> settingName(setting, true);
            };
        }
        if (chinese && ArmorStatusHud.MODULE_ID.equals(module.id()) && "Style".equals(setting.name())) {
            return "样式";
        }
        return settingName(setting, chinese);
    }

    public static String optionName(ClientSetting setting, String option, boolean chinese) {
        if ("NORMAL".equals(option) && setting.options().contains("CLARITY")) return text(chinese, "普通", "Normal");
        return switch (option) {
            case "PVP" -> "PvP GUI";
            case "CLASSIC" -> text(chinese, "经典 GUI", "Classic GUI");
            case "ZH_CN" -> "中文";
            case "EN_US" -> "English";
            case "HUD_PALETTE" -> text(chinese, "跟随 HUD 配色", "HUD Palette");
            case "HOTBAR" -> text(chinese, "快捷栏", "Hotbar");
            case "CLEAN" -> text(chinese, "简洁", "Clean");
            case "HORIZONTAL" -> text(chinese, "横向", "Horizontal");
            case "VERTICAL" -> text(chinese, "纵向", "Vertical");
            case "PERCENT" -> text(chinese, "百分比", "Percentage");
            case "REMAINING" -> text(chinese, "剩余值", "Remaining");
            case "CLARITY" -> "Clarity";
            default -> chinese ? chineseOption(option) : option;
        };
    }

    private static String chineseOption(String option) {
        return switch (option) {
            case "Vanilla" -> "原版夜视";
            case "Gamma" -> "伽马";
            case "OFF" -> "关闭";
            case "IN" -> "横向滑入";
            case "IN_VERTICAL" -> "纵向滑入";
            case "WIDTH" -> "按文字宽度";
            case "ABC" -> "按字母顺序";
            case "STATIC" -> "固定颜色";
            case "WAVY" -> "波动颜色";
            case "RAINBOW" -> "彩虹";
            case "RAINBOW_2" -> "彩虹 2";
            case "CHROMA" -> "同步变色";
            case "ASTOLFO" -> "Astolfo 渐变";
            case "CUSTOM1" -> "自定义单色";
            case "CUSTOM12" -> "自定义双色";
            case "CUSTOM123" -> "自定义三色";
            case "CATEGORY" -> "按分类配色";
            case "TRANS" -> "粉蓝渐变";
            case "NONE" -> "无";
            case "LEFT" -> "左侧";
            case "BELOW" -> "下方";
            case "RIGHT" -> "右侧";
            case "FULL" -> "完整边框";
            case "UP" -> "上方";
            case "DOWN" -> "下方";
            case "WHITE" -> "白色";
            case "COLOR" -> "主题色";
            case "BREATH" -> "呼吸";
            case "SOLID" -> "纯色";
            case "SQUARE" -> "方形";
            case "CIRCLE" -> "圆形";
            case "Before Name" -> "名字前";
            case "Before Line" -> "消息行前";
            case "UUID and Heuristic" -> "UUID 与智能识别";
            case "UUID Only" -> "仅 UUID";
            case "Heuristic Only" -> "仅智能识别";
            case "DEFAULT" -> "默认";
            case "TRANSPARENT" -> "透明";
            case "SHARPNESS_ESTIMATE" -> "锋利等级估算";
            case "KILL_COUNT" -> "击杀数";
            case "Always" -> "始终显示";
            case "Toggled" -> "随 F3+B 切换";
            case "Hovered" -> "准星指向时";
            case "Never" -> "不显示";
            case "Normal" -> "实线";
            case "Dashed" -> "虚线";
            case "NORMAL" -> "可见部分";
            case "ALWAYS_PASS" -> "始终绘制";
            case "HIDDEN_ONLY" -> "仅遮挡部分";
            case "ALL" -> "全部面";
            case "AIR_EXPOSED" -> "外露面";
            case "CONCEALED" -> "被相邻方块挡住的面";
            case "LOOKAT" -> "准星指向的面";
            case "CLASSIC_BOX" -> "方框";
            case "COLLISION_SHAPE" -> "原版轮廓";
            case "MODEL_SHAPE" -> "模型轮廓";
            default -> cleanName(option);
        };
    }

    public static String settingDescription(ClientSetting setting, boolean chinese) {
        if (HitboxGuiSettings.isInheritanceSwitch(setting)) {
            return text(chinese, "开启后沿用通用设置，关闭后可单独调整这一类实体。",
                "Use the general settings. Turn off to customize this entity type.");
        }
        if (!chinese) return setting.description();
        String description = setting.description();
        if (description.startsWith("Hitbox settings for ")) {
            String category = description.substring("Hitbox settings for ".length()).toLowerCase(Locale.ROOT);
            return HITBOX_CATEGORIES.getOrDefault(category, category) + "边框设置";
        }
        return DESCRIPTIONS.getOrDefault(description, description);
    }

    private static String cleanName(String name) {
        return name.replace("...", "").replace('-', ' ').replace('_', ' ');
    }
}
