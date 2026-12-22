package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.game.JoriOffer
import com.example.game.MoveOption
import com.example.game.PlayerColor
import com.example.ui.theme.BrassGold
import com.example.ui.theme.BrassGoldBright
import com.example.ui.theme.CreamText
import com.example.ui.theme.MahoganyDark
import com.example.ui.theme.MutedSandText
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.WalnutBorder
import com.example.ui.theme.WalnutElevated
import com.example.ui.theme.WalnutSurface

@Composable
fun RulesDialog(onDismiss: () -> Unit) {
    var isUrdu by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = WalnutElevated,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, BrassGold, RoundedCornerShape(24.dp)),
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isUrdu) "شاہی اصول" else "ROYAL RULES",
                        style = MaterialTheme.typography.headlineSmall,
                        color = BrassGoldBright,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close rules",
                            tint = CreamText,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Clean English / اردو Language Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(WalnutSurface)
                        .border(1.dp, BrassGold.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Surface(
                        onClick = { isUrdu = false },
                        color = if (!isUrdu) BrassGold else Color.Transparent,
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("rules_lang_en"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "English",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (!isUrdu) MahoganyDark else CreamText,
                            )
                        }
                    }
                    Surface(
                        onClick = { isUrdu = true },
                        color = if (isUrdu) BrassGold else Color.Transparent,
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("rules_lang_ur"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "اردو",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isUrdu) MahoganyDark else CreamText,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                val layoutDir = if (isUrdu) LayoutDirection.Rtl else LayoutDirection.Ltr
                CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (isUrdu) {
                            RuleDetailCard(
                                icon = Icons.Rounded.Lock,
                                title = "1۔ گھر میں داخل ہونے کے لیے گٹی مارنا ضروری ہے",
                                body = "جب تک آپ کم از کم 1 مخالف گٹی نہیں مار لیتے، آپ اپنے رنگ کے 5 ہوم اسٹریچ خانوں میں داخل نہیں ہو سکتے۔ لاک کھلنے تک آپ کی گٹی باہر والے چکر میں گھومتی رہے گی۔",
                            )
                            RuleDetailCard(
                                icon = Icons.Rounded.LockOpen,
                                title = "2۔ قیدی گٹی (گٹی قید)",
                                body = "ماری گئی گٹی واپس اپنے گھر نہیں جاتی بلکہ مارنے والے کے قید خانے میں چلی جاتی ہے۔ قیدی گٹی کو چھڑانے کے لیے `1` آنا ضروری ہے۔ آزاد ہونے والی گٹی ہوم بیس میں واپس جاتی ہے اور بورڈ پر لانے کے لیے `6` آنا ضروری ہے۔",
                            )
                            RuleDetailCard(
                                icon = Icons.Rounded.Shield,
                                title = "3۔ جوڑی کے مکمل اصول",
                                body = "• بورڈ کے کسی بھی عام یا محفوظ خانے (اسٹارٹ/اسٹار) پر دو ہم رنگ گٹیاں آئیں تو آپ کو \"Make Jori\" یا \"Keep Separate\" کا اختیار ملتا ہے۔\n• جوڑی بننے کے بعد صرف 8 محفوظ اسٹاپس (ستاروں اور اسٹارٹ) پر ہی \"Split Jori\" بٹن سے الگ کی جا سکتی ہے، عام خانے پر نہیں۔\n• جوڑی صرف مخالف کی جوڑی (2 بمقابلہ 2) کو مار سکتی ہے، سنگل گٹی کو نہیں۔ اسی طرح سنگل گٹی جوڑی کے اوپر سے نہیں گزر سکتی۔\n• جوڑی صرف جفت نمبروں (2، 4، 6) پر آدھے قدم چلتی ہے۔\n• جب جوڑی ہوم اسٹریچ (آخری 5 خانوں) میں داخل ہوتی ہے تو خودکار طور پر 2 الگ گٹیوں میں تقسیم ہو جاتی ہے۔",
                            )
                            RuleDetailCard(
                                icon = Icons.Rounded.Handshake,
                                title = "4۔ پارٹنر کی مدد (2 بمقابلہ 2 ٹیم موڈ)",
                                body = "آمنے سامنے بیٹھے کھلاڑی ساتھی ہیں۔ جب ایک کھلاڑی اپنی چاروں گٹیاں پاس کر لے تو وہ ڈائس چلاتا رہتا ہے۔ `6` آنے پر اس کا اسسٹ موڈ کھل جاتا ہے اور وہ ساتھی کی گٹیاں چلا سکتا ہے۔",
                            )
                            RuleDetailCard(
                                icon = Icons.Rounded.Shield,
                                title = "5۔ 1-ڈائس اور 2-ڈائس میں چھکوں کی حد",
                                body = "• 1-ڈائس موڈ میں `6` پر اضافی باری ملتی ہے اور لگاتار 3 چھکوں پر باری منسوخ ہو جاتی ہے۔\n• 2-ڈائس موڈ میں صرف ڈبل چھکے ([6][6]) پر اضافی باری ملتی ہے اور ایک ہی باری میں کل 6 چھکوں پر باری منسوخ ہو جاتی ہے۔",
                            )
                            RuleDetailCard(
                                icon = Icons.Rounded.Lock,
                                title = "6۔ گٹی مارنے کے بعد لاک پابندی",
                                body = "مخالف گٹی مارنے والی گٹی اس باری کے باقی ڈائس یا بونس رول میں دوبارہ نہیں چلائی جا سکتی، جب تک کوئی دوسری گٹی حرکت کرنے کے قابل ہو۔",
                            )
                            RuleDetailCard(
                                icon = Icons.Rounded.EmojiEvents,
                                title = "7۔ بونس رول (مارنے اور گھر پہنچنے پر)",
                                body = "مخالف گٹی مارنے یا اپنی کسی گٹی کے مرکز (گھر) پہنچنے پر کھلاڑی کو فوراً ایک اضافی بونس رول ملتا ہے۔",
                            )
                        } else {
                            RuleDetailCard(
                                icon = Icons.Rounded.Lock,
                                title = "1. Kill to Enter Home",
                                body = "You cannot enter your 5 colored home-stretch squares until you capture at least 1 opponent token. A brass lock stays on your entrance until unlocked; reaching it early loops your token around the outer track.",
                            )
                            RuleDetailCard(
                                icon = Icons.Rounded.LockOpen,
                                title = "2. Hostage Capture (Goti Qaid)",
                                body = "Captured tokens are held hostage in the captor's prison tray instead of going home. Roll a 1 to rescue 1 hostage token back to your Home Base (inside the yard) — roll a 6 to bring it back onto the board.",
                            )
                            RuleDetailCard(
                                icon = Icons.Rounded.Shield,
                                title = "3. Complete Jori Rules",
                                body = "• Optional on ANY board square (normal tile or Safe Stop): when 2 same-color tokens land together, choose \"Make Jori\" or \"Keep Separate\".\n• Splitting Limit: once formed, a Jori can ONLY be split manually on one of the 8 Safe Stops (Stars/Starts).\n• Equal-vs-Equal Combat ONLY: a Jori can only capture an opponent's Jori (never a single token). A single token cannot capture or pass over a Jori.\n• Movement Limit: a Jori moves only on EVEN dice (2, 4, 6) by half the roll.\n• Auto-Split in Home Stretch: entering your final 5 home-stretch boxes automatically splits the Jori back into 2 individual tokens.",
                            )
                            RuleDetailCard(
                                icon = Icons.Rounded.Handshake,
                                title = "4. Partner Assist (Team 2v2)",
                                body = "Opposite seats are partners. When you finish all 4 tokens, keep rolling! Rolling a 6 (on either die in 2-Dice mode) unlocks Assist Mode so your rolls move your partner's tokens.",
                            )
                            RuleDetailCard(
                                icon = Icons.Rounded.Shield,
                                title = "5. 1-Dice & 2-Dice Sixes Limit",
                                body = "In 1-Dice Mode, a 6 grants an extra turn (3 consecutive sixes cancels the turn). In 2-Dice Mode, ONLY double-6 ([6][6]) grants an extra turn (6 total sixes in one turn cancels it).",
                            )
                            RuleDetailCard(
                                icon = Icons.Rounded.Lock,
                                title = "6. Post-Kill Token Lock",
                                body = "After capturing an opponent token, the killer token cannot be reused for remaining dice or bonus rolls in that same turn unless no other legal token can move.",
                            )
                            RuleDetailCard(
                                icon = Icons.Rounded.EmojiEvents,
                                title = "7. Bonus Rolls (Capture & Home Reach)",
                                body = "Capturing an opponent token OR reaching the center home triangle (Goti Pass) grants an immediate Bonus Roll in both 1-Dice and 2-Dice modes!",
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = MahoganyDark),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("close_rules_button"),
                ) {
                    Text(
                        text = if (isUrdu) "سمجھ گیا" else "Got It",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

@Composable
private fun RuleDetailCard(icon: ImageVector, title: String, body: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(WalnutSurface)
            .border(1.dp, WalnutBorder, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(BrassGold.copy(alpha = 0.2f)),
        ) {
            Icon(icon, contentDescription = null, tint = BrassGoldBright, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = BrassGoldBright)
            Spacer(Modifier.height(3.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = CreamText.copy(alpha = 0.92f))
        }
    }
}

@Composable
fun JoriChoiceDialog(
    offer: JoriOffer,
    onMakeJori: () -> Unit,
    onKeepSeparate: () -> Unit,
) {
    val pal = offer.owner.palette()
    Dialog(onDismissRequest = onKeepSeparate) {
        Surface(
            color = WalnutElevated,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, BrassGoldBright, RoundedCornerShape(24.dp)),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(pal.primary.copy(alpha = 0.22f))
                        .border(1.5.dp, BrassGoldBright, CircleShape),
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = BrassGoldBright, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.height(12.dp))
                val isSafeTile = com.example.game.BoardGeometry.isSafeSquare(offer.trackIndex)
                Text(
                    text = if (isSafeTile) "SAFE STOP · MAKE JORI?" else "MAKE A JORI?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = BrassGoldBright,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isSafeTile) {
                        "You have 2 tokens on this safe stop. Pair them into a Jori (moves on 2, 4, 6; captures enemy Jori only) or keep them separate?"
                    } else {
                        "You have 2 tokens on this square. Pair them into a Jori (moves on 2, 4, 6; splits only on Safe Stops) or keep them separate?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = CreamText.copy(alpha = 0.9f),
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onMakeJori,
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = MahoganyDark),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("make_jori_button"),
                ) {
                    Text("Make Jori (×2)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onKeepSeparate,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("keep_separate_button"),
                ) {
                    Text("Keep Separate", color = CreamText)
                }
            }
        }
    }
}

@Composable
fun PlayerNamesDialog(
    currentNames: Map<PlayerColor, String>,
    onSave: (Map<PlayerColor, String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val editable = remember(currentNames) {
        mutableStateMapOf<PlayerColor, String>().apply {
            PlayerColor.entries.forEach { c ->
                put(c, currentNames[c] ?: c.displayName)
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = WalnutElevated,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, BrassGold, RoundedCornerShape(24.dp)),
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("PLAYER NAMES", style = MaterialTheme.typography.headlineSmall, color = BrassGoldBright)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = CreamText, modifier = Modifier.size(22.dp))
                    }
                }
                Text(
                    text = "Saved locally and shown on dice cards, turns & match history.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSandText,
                )
                Spacer(Modifier.height(14.dp))

                PlayerColor.entries.forEach { color ->
                    val pal = color.palette()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(pal.primary)
                                .border(1.5.dp, BrassGoldBright, CircleShape),
                        )
                        Spacer(Modifier.width(10.dp))
                        OutlinedTextField(
                            value = editable[color] ?: color.displayName,
                            onValueChange = { editable[color] = it.take(16) },
                            label = { Text("${color.displayName} Seat") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BrassGoldBright,
                                unfocusedBorderColor = WalnutBorder,
                                focusedLabelColor = BrassGoldBright,
                                unfocusedLabelColor = MutedSandText,
                                focusedTextColor = CreamText,
                                unfocusedTextColor = CreamText,
                                cursorColor = BrassGoldBright,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("player_name_input_${color.name.lowercase()}"),
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        onSave(PlayerColor.entries.associateWith { c ->
                            editable[c]?.trim()?.ifBlank { c.displayName } ?: c.displayName
                        })
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = MahoganyDark),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_player_names_button"),
                ) {
                    Text("Save Names", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}

@Composable
fun AboutDeveloperDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val phoneDisplay = "0339-3300789"
    val phoneDial = "tel:03393300789"
    val whatsAppUrl = "https://wa.me/923393300789"

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = WalnutElevated,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, BrassGoldBright, RoundedCornerShape(24.dp)),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(BrassGoldBright, BrassGold))),
                ) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = MahoganyDark, modifier = Modifier.size(34.dp))
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "ABOUT ROYAL LUDO",
                    style = MaterialTheme.typography.headlineSmall,
                    color = BrassGoldBright,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Developer",
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedSandText,
                )
                Text(
                    text = "M. Tauqeer (Muhammad Tauqeer)",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = CreamText,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                Surface(
                    color = WalnutSurface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, BrassGold.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        .clickable {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse(phoneDial)))
                            }
                        }
                        .testTag("about_contact_phone"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = "Call developer", tint = BrassGoldBright, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Contact: $phoneDisplay",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = BrassGoldBright,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse(phoneDial)))
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("about_dial_button"),
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = null, tint = CreamText, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Call", color = CreamText)
                    }
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(whatsAppUrl)))
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess, contentColor = Color.White),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("about_whatsapp_button"),
                    ) {
                        Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("WhatsApp")
                    }
                }

                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text("Close", color = BrassGoldBright)
                }
            }
        }
    }
}

@Composable
fun HostageRescueDialog(
    rescueOptions: List<MoveOption.RescueHostage>,
    onSelect: (MoveOption.RescueHostage) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = WalnutElevated,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, BrassGold, RoundedCornerShape(24.dp)),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "RESCUE HOSTAGE",
                    style = MaterialTheme.typography.headlineSmall,
                    color = BrassGoldBright,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "You rolled a 1! Choose a captive token to free from prison:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSandText,
                )
                Spacer(Modifier.height(14.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rescueOptions.forEachIndexed { idx, opt ->
                        val ownerPal = opt.actingColor.palette()
                        val captorPal = opt.captorColor.palette()
                        Surface(
                            onClick = { onSelect(opt) },
                            color = WalnutSurface,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, ownerPal.light.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                                .testTag("rescue_option_$idx"),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(ownerPal.primary)
                                        .border(1.5.dp, BrassGoldBright, CircleShape),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${opt.actingColor.displayName} Token #${opt.hostageTokenId.substringAfterLast("_").toIntOrNull()?.plus(1) ?: idx + 1}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = CreamText,
                                    )
                                    Text(
                                        text = "Held by ${opt.captorColor.displayName} · returns to Home Base (roll 6 to enter)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = captorPal.light,
                                    )
                                }
                                Text(
                                    text = "FREE",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = BrassGoldBright,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("Keep Rolling / Choose Board Move", color = CreamText)
                }
            }
        }
    }
}

@Composable
fun VictoryDialog(
    winnerLabel: String,
    winnerColors: List<PlayerColor>,
    onPlayAgain: () -> Unit,
    onMenu: () -> Unit,
) {
    Dialog(onDismissRequest = {}) {
        Surface(
            color = WalnutElevated,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(2.dp, BrassGoldBright, RoundedCornerShape(26.dp)),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(listOf(BrassGoldBright, BrassGold, Color(0xFF7B5416)))
                        ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = MahoganyDark,
                        modifier = Modifier.size(40.dp),
                    )
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "VICTORY",
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.5.sp),
                    color = BrassGold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = winnerLabel,
                    style = MaterialTheme.typography.headlineLarge,
                    color = CreamText,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    winnerColors.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(c.palette().primary)
                                .border(2.dp, BrassGoldBright, CircleShape),
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))
                Button(
                    onClick = onPlayAgain,
                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold, contentColor = MahoganyDark),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("play_again_button"),
                ) {
                    Text(stringResource(R.string.play_again), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onMenu,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("victory_menu_button"),
                ) {
                    Text(stringResource(R.string.back_to_menu), color = CreamText)
                }
            }
        }
    }
}
