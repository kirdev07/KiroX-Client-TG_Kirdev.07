package com.kirox.app.ui.v3.screens.groups

import com.kirox.app.ui.v3.model.kxCount
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kirox.app.ui.v3.KxScreenCtx
import com.kirox.app.ui.v3.screens.settings.StoreErrorToasts
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalClipboardManager
import com.kirox.app.ui.v3.components.*
import com.kirox.app.ui.v3.theme.*

private data class GMember(val p: GxPerson, val status: String, val online: Boolean, val role: String? = null, val roleBg: Color = Color.Transparent, val roleInk: Color = Color.Transparent)

// Board demo (no chat id). With "Group:<chatId>" the screen reads store.groupInfo / members / inviteLinks / boostStatus.
private val GMembers = listOf(
    GMember(GxPeople.me, "в сети", true, "владелец", Color(0x29FFD27A), Color(0xFFFFD27A)),
    GMember(GxPeople.maxim, "в сети", true, "админ", Color(0x298FD3AC), Kx.accent),
    GMember(GxPeople.anna, "в сети 5 мин назад", false),
    GMember(GxPeople.ilya, "в сети недавно", false),
)
private val SlowOpts = listOf("Выкл.", "10 с", "30 с", "1 мин", "5 мин", "15 мин", "1 ч")
private val SlowSecs = listOf(0, 10, 30, 60, 300, 900, 3600)
private data class GTool(val icon: ImageVector, val label: String, val value: String, val ink: Color, val board: String)
private val GTools = listOf(
    GTool(Icons.Rounded.History, "Недавние действия", "48 ч", Color(0xFFA9CBF5), "AdminLog"),
    GTool(Icons.Rounded.AddReaction, "Реакции", "Все", Color(0xFFFF9CC8), "AllowedReacts"),
    GTool(Icons.Rounded.AdminPanelSettings, "Администраторы", "2", Color(0xFFFFD27A), "AdminRights"),
    GTool(Icons.Rounded.LockPerson, "Разрешения", "9 из 13", Kx.accent, "Restrict"),
    GTool(Icons.Rounded.StickyNote2, "Стикеры группы", "kiroX", Color(0xFFC9A6FF), "GroupStickers"),
    GTool(Icons.Rounded.Link, "Пригласительные ссылки", "3", Color(0xFFFFAE80), "Invite"),
)
/** wave3-account: on a real group the tools also open the anti-spam board. */
private val GAntiSpam = GTool(Icons.Rounded.HealthAndSafety, "Защита от спама", "", Color(0xFF8FD3AC), "AntiSpam")

/** Board «Группа и управление»: group hero, 4 actions, about, members; «Управление» slides in from the right. */
@Composable
fun GroupScreen(ctx: KxScreenCtx) {
    val store = ctx.store
    val chatId = gxChatId(ctx.arg)
    var peerMenu by remember { mutableStateOf(false) }
    val header = chatId?.let { store.header(it) }
    val info = gxLoad(chatId) { chatId?.let { store.groupInfo(it) } }
    val memberList = gxLoad(chatId) { chatId?.let { store.members(it) } }
    val links = gxLoad(chatId) { chatId?.let { store.inviteLinks(it) } }
    val boost = gxLoad(chatId) { chatId?.let { store.boostStatus(it) } }
    val title = header?.title ?: "Команда kiroX"
    val members = info?.members?.takeIf { it > 0 } ?: header?.members?.takeIf { it > 0 } ?: if (chatId == null) 128 else 0
    val online = if (header == null) "14 в сети" else header.status.split(',').map { it.trim() }.firstOrNull { "в сети" in it } ?: ""
    val about = if (chatId == null) "Обсуждаем сборки kiroX, баги и идеи. Пишите вежливо 🙌" else info?.description.orEmpty()
    val link = if (chatId == null) "t.me/kirox_team" else info?.username?.takeIf { it.isNotBlank() }?.let { "t.me/$it" } ?: links?.firstOrNull { it.primary }?.link?.removePrefix("https://")
    val shownMembers = if (chatId == null) GMembers else memberList.orEmpty().take(4).map { m ->
        when (m.role) {
            "Создатель" -> GMember(gxPerson(m.name, m.userId), m.status, m.status == "в сети", "владелец", Color(0x29FFD27A), Color(0xFFFFD27A))
            "Администратор" -> GMember(gxPerson(m.name, m.userId), m.status, m.status == "в сети", "админ", Color(0x298FD3AC), Kx.accent)
            else -> GMember(gxPerson(m.name, m.userId), m.status, m.status == "в сети")
        }
    }
    val tools = if (chatId == null) GTools else (GTools + GAntiSpam).map { t ->
        when (t.board) {
            "AllowedReacts" -> t.copy(value = info?.reactions.let { r -> when { info == null -> ""; r == null -> "Все"; r.isEmpty() -> "Нет"; else -> "${r.size}" } })
            "AdminRights" -> t.copy(value = memberList?.count { it.role == "Создатель" || it.role == "Администратор" }?.toString() ?: "")
            "Restrict" -> t.copy(value = "")
            "GroupStickers" -> t.copy(value = if (info == null) "" else if (info.stickerSetId != 0L) "Есть" else "Нет")
            "Invite" -> t.copy(value = links?.size?.toString() ?: "")
            else -> t
        }.let { it.copy(board = it.board + ":" + chatId) }
    }
    var manage by rememberSaveable { mutableStateOf(false) }
    var slow by rememberSaveable { mutableIntStateOf(0) }
    var req by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(info) { info?.let { i -> slow = SlowSecs.indexOfFirst { it >= i.slowModeSeconds }.coerceAtLeast(0); req = i.joinByRequest } }
    StoreErrorToasts(ctx)
    var mutedLocal by rememberSaveable { mutableStateOf(false) }
    val muted = header?.muted ?: mutedLocal
    val clipboard = LocalClipboardManager.current

    Box(Modifier.fillMaxSize().background(Kx.bg)) {
        Box(Modifier.fillMaxWidth().height(280.dp).background(Brush.verticalGradient(listOf(Color(0x802E6B66), Color(0x000A0C0B)))))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(bottom = 24.dp)) {
            Column(Modifier.fillMaxWidth().padding(top = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.gxPopIn(500).size(100.dp).shadow(28.dp, RoundedCornerShape(34.dp), ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(RoundedCornerShape(34.dp)).cssLinear(140f, Color(0xFF2E8A80), Color(0xFF133A36)), contentAlignment = Alignment.Center) {
                    Text(title.take(1).uppercase(), style = KxType.style(40.sp, FontWeight.ExtraBold, Color(0xFFD0F5F1)))
                    header?.avatar?.let { KxImage(it, Modifier.matchParentSize(), maxPx = 300) } // the group's real Telegram photo
                }
                Text(title, style = KxType.style(22.sp, FontWeight.ExtraBold), modifier = Modifier.padding(top = 12.dp))
                Row {
                    Text("Группа" + (if (members > 0) " · $members ${gxPlural(members, "участник", "участника", "участников")}" else "") + (if (online.isNotEmpty()) " · " else ""), style = KxType.style(13.sp, color = Kx.text3))
                    Text(online, style = KxType.style(13.sp, color = Kx.accent))
                }
            }
            Row(Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GAction(if (muted) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications, "Звук", Modifier.weight(1f)) {
                    if (chatId != null) ctx.store.setMuted(chatId, !muted) else mutedLocal = !mutedLocal
                }
                GAction(Icons.Outlined.Search, "Поиск", Modifier.weight(1f)) { ctx.open(if (chatId != null) "ChatSearch:$chatId" else "ChatSearch") }
                GAction(Icons.Rounded.Videocam, "Видеочат", Modifier.weight(1f)) { if (chatId != null && ctx.store !is com.kirox.app.ui.v3.demo.KxDemoStore) ctx.store.joinGroupCall(chatId) else ctx.open("GroupCall") }
                // critique-C P2: drawn like the other three (the outline read as «selected»).
                GAction(Icons.Rounded.AdminPanelSettings, "Управление", Modifier.weight(1f)) { manage = true }
            }
            Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Kx.w(.045f)).padding(horizontal = 14.dp, vertical = 12.dp)) {
                if (about.isNotEmpty()) Text(about, style = KxType.style(14.sp, lineHeight = 19.sp))
                if (link != null) Row(Modifier.padding(top = 8.dp).kxClick("Скопировать ссылку") { clipboard.setText(AnnotatedString("https://$link")); ctx.toast("Ссылка скопирована") },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Outlined.Link, null, Modifier.size(18.dp), tint = Kx.accent)
                    Text(link, style = KxType.style(13.sp, color = Kx.accent))
                }
            }
            Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp)) {
                Row(Modifier.fillMaxWidth().kxClick("Все участники") { ctx.open(if (chatId != null) "Members:$chatId" else "Members") }.padding(start = 4.dp, end = 4.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Участники", style = KxType.style(13.sp, FontWeight.ExtraBold, Kx.accent), modifier = Modifier.weight(1f))
                    Text("$members", style = KxType.style(12.sp, color = Kx.text4))
                }
                Row(Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(16.dp)).kxClick { ctx.open(if (chatId != null) "Members:$chatId" else "Members") }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0x248FD3AC)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.PersonAdd, null, Modifier.size(24.dp), tint = Kx.accent)
                    }
                    Text("Добавить участников", style = KxType.style(14.sp, FontWeight.Bold, Kx.accent))
                }
                // critique-C P2: shared media entry (Telegram users expect it on a group profile).
                Row(Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(16.dp)).kxClick { ctx.open(if (chatId != null) "SharedMedia:$chatId" else "SharedMedia") }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Kx.w(.06f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(22.dp), tint = Kx.text2)
                    }
                    Text("Медиа, файлы и ссылки", style = KxType.style(14.sp, FontWeight.SemiBold), modifier = Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(20.dp), tint = Kx.text4)
                }
                shownMembers.forEach { m ->
                    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GxLetter(m.p.letter, m.p.from, m.p.to, m.p.ink, online = m.online)
                        Column(Modifier.weight(1f)) {
                            Text(m.p.name, style = KxType.style(15.sp, FontWeight.SemiBold), maxLines = 1)
                            Text(m.status, style = KxType.style(12.sp, color = Kx.text4), maxLines = 1)
                        }
                        if (m.role != null) Text(m.role, style = KxType.style(11.sp, FontWeight.Bold, m.roleInk),
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(m.roleBg).padding(horizontal = 9.dp, vertical = 3.dp))
                    }
                }
                if (members > shownMembers.size) Row(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(16.dp))
                    .kxClick("Показать всех участников") { ctx.open(if (chatId != null) "Members:$chatId" else "Members") }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.ExpandMore, null, Modifier.size(20.dp), tint = Kx.accent)
                    Text("Показать всех · ${kxCount(members)}", style = KxType.style(14.sp, FontWeight.Bold, Kx.accent))
                }
            }
        }
        Row(Modifier.statusBarsPadding().padding(10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GxGlassButton(Icons.AutoMirrored.Rounded.ArrowBack, "Назад", onClick = ctx.back)
            Spacer(Modifier.weight(1f))
            GxGlassButton(Icons.Rounded.MoreVert, "Ещё") { if (chatId != null) peerMenu = true else ctx.toast("Меню группы — на реальном аккаунте") }
        }
        if (peerMenu && chatId != null) com.kirox.app.ui.v3.screens.ChatMenuSheet(store.header(chatId), onDismiss = { peerMenu = false }, onOpen = ctx.open)

        AnimatedVisibility(manage, enter = slideInHorizontally(tween(380, easing = CubicBezierEasing(.2f, .9f, .25f, 1f))) { it },
            exit = slideOutHorizontally(tween(300)) { it }) {
            BackHandler { manage = false }
            GManage(ctx, chatId, boost, tools, slow, { slow = it; if (chatId != null) store.setSlowMode(chatId, SlowSecs[it]) },
                req, { req = !req; if (chatId != null) store.setJoinByRequest(chatId, req) }) { manage = false }
        }
    }
}

@Composable
private fun GAction(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.height(60.dp).clip(RoundedCornerShape(20.dp)).background(Kx.w(.06f)).kxClick(label, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
        Icon(icon, null, Modifier.size(24.dp), tint = Kx.accent)
        Text(label, style = KxType.style(11.sp, FontWeight.SemiBold), maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
private fun GManage(ctx: KxScreenCtx, chatId: Long?, boost: com.kirox.app.ui.v3.model.KxBoostStatus?, tools: List<GTool>, slow: Int, onSlow: (Int) -> Unit, req: Boolean, onReq: () -> Unit, onBack: () -> Unit) {
    GxSubScreen("Управление", onBack) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).cssLinear(150f, Color(0x4D6E58C9), Kx.w(.03f))
                .border(1.dp, Color(0x38C9A6FF), RoundedCornerShape(22.dp)).kxClick("Бусты") { ctx.open(if (chatId != null) "Boosts:$chatId" else "Boosts") }.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.RocketLaunch, null, Modifier.size(24.dp), tint = Color(0xFFE6C3FF))
                    // Board demo: level 2, 7 of 10; with a chat: store.boostStatus.
                    val lvl = if (chatId == null) 2 else boost?.level ?: 0
                    val have = if (chatId == null) 7 else boost?.let { it.boosts - it.levelStart } ?: 0
                    val need = if (chatId == null) 10 else boost?.let { (it.nextLevel - it.levelStart).coerceAtLeast(1) } ?: 1
                    Text("Бусты · уровень $lvl", style = KxType.style(15.sp, FontWeight.Bold), modifier = Modifier.weight(1f))
                    Text("$have из $need", style = KxType.style(12.sp, color = Color(0xFFC9B8F0)))
                }
                val frac = if (chatId == null) .7f else boost?.let { ((it.boosts - it.levelStart).toFloat() / (it.nextLevel - it.levelStart).coerceAtLeast(1)).coerceIn(0f, 1f) } ?: 0f
                val left = if (chatId == null) 3 else boost?.let { (it.nextLevel - it.boosts).coerceAtLeast(0) } ?: 0
                Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Kx.w(.1f))) {
                    Box(Modifier.fillMaxWidth(frac.coerceAtLeast(.001f)).fillMaxHeight().gxGrowX(800, 200).clip(RoundedCornerShape(4.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFFC9A6FF), Kx.accent))))
                }
                Text("Ещё $left ${gxPlural(left, "буст", "буста", "бустов")} — и откроются свои обои и эмодзи-статус", style = KxType.style(12.sp, color = Color(0xFFC9B8F0)), modifier = Modifier.padding(top = 8.dp))
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Kx.w(.045f)).padding(horizontal = 14.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("Медленный режим", style = KxType.style(14.sp, FontWeight.SemiBold), modifier = Modifier.weight(1f).alignByBaseline())
                    Text(if (slow == 0) "Выключен" else "Раз в " + SlowOpts[slow], style = KxType.style(13.sp, FontWeight.Bold, Kx.accent), modifier = Modifier.alignByBaseline())
                }
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    SlowOpts.forEachIndexed { i, label ->
                        val on = i == slow
                        val bg by animateColorAsState(if (on) Kx.accent else Kx.w(.07f), tween(250), label = "slow")
                        Box(Modifier.weight(1f).height(30.dp).clip(RoundedCornerShape(10.dp)).background(bg).kxClick(label, Role.RadioButton) { onSlow(i) },
                            contentAlignment = Alignment.Center) {
                            Text(label, style = KxType.style(11.sp, FontWeight.Bold, if (on) Kx.onAccent else Kx.text2), maxLines = 1)
                        }
                    }
                }
            }
            tools.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { t ->
                        Column(Modifier.weight(1f).height(76.dp).clip(RoundedCornerShape(20.dp)).background(Kx.w(.045f)).kxClick(t.label) { ctx.open(t.board) }.padding(12.dp),
                            verticalArrangement = Arrangement.SpaceBetween) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Icon(t.icon, null, Modifier.size(22.dp), tint = t.ink)
                                Text(t.value, style = KxType.style(11.sp, FontWeight.Bold, Kx.text3))
                            }
                            Text(t.label, style = KxType.style(13.sp, FontWeight.SemiBold), maxLines = 1)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(20.dp)).background(Kx.w(.045f)).kxClick(role = Role.Switch, onClick = onReq).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.HowToReg, null, Modifier.size(20.dp), tint = Kx.text4)
                Column(Modifier.weight(1f)) {
                    Text("Вступление по заявке", style = KxType.style(14.sp))
                    Text(if (req) "Новые участники ждут одобрения" else "Вступить может любой со ссылкой", style = KxType.style(11.sp, color = Kx.text4))
                }
                KxSwitch(req, width = 44.dp, height = 26.dp, knob = 20.dp, trackOn = Kx.accent, trackOff = Kx.badgeMuted, knobOn = Color.White, knobOff = Color.White)
            }
        }
    }
}
