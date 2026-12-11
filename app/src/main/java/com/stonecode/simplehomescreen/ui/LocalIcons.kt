package com.stonecode.simplehomescreen.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Local replacements for the few Material Symbols that live only in
 * `material-icons-extended`. Hand-authored from the official Material Symbols
 * Rounded 24dp path data so the app can drop the ~55 MB extended icon library
 * while keeping identical glyph shapes. Keep these in sync with the upstream
 * icons if a category is ever renamed.
 */
private val IconStroke = SolidColor(Color.Black)
private const val IconStrokeWidth = 2.0f

internal val SportsEsportsIcon: ImageVector
    get() = ImageVector.Builder(
        name = "SportsEsports",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 960f,
        viewportHeight = 960f,
    ).apply {
        path(fill = IconStroke) {
            // Material Symbols "sports_esports" (gamepad) Rounded
            moveTo(280f, 680f)
            curveTo(245f, 680f, 215.5f, 667.833f, 191.5f, 643.5f)
            curveTo(167.5f, 619.167f, 155.5f, 590f, 155.5f, 556f)
            curveTo(155.5f, 552f, 156.167f, 543f, 157.5f, 529f)
            lineTo(182f, 411f)
            curveTo(187.667f, 384.333f, 201.333f, 362.5f, 223f, 345.5f)
            curveTo(244.667f, 328.5f, 269.667f, 320f, 298f, 320f)
            lineTo(662f, 320f)
            curveTo(690.333f, 320f, 715.333f, 328.5f, 737f, 345.5f)
            curveTo(758.667f, 362.5f, 772.333f, 384.333f, 778f, 411f)
            lineTo(802.5f, 529f)
            curveTo(803.833f, 537f, 804.667f, 544.167f, 805f, 550.5f)
            curveTo(805.333f, 556.833f, 805.5f, 561.667f, 805.5f, 565f)
            curveTo(805.5f, 599.667f, 793.25f, 628.833f, 768.75f, 652.5f)
            curveTo(744.25f, 676.167f, 715.333f, 688f, 682f, 688f)
            curveTo(661.333f, 688f, 642.667f, 683.667f, 626f, 675f)
            curveTo(609.333f, 666.333f, 594.667f, 654.667f, 582f, 640f)
            lineTo(548f, 600f)
            lineTo(412f, 600f)
            lineTo(378f, 640f)
            curveTo(365.333f, 654.667f, 350.667f, 666.333f, 334f, 675f)
            curveTo(317.333f, 683.667f, 299.333f, 688f, 280f, 688f)
            lineTo(280f, 680f)
            close()
            moveTo(274f, 608f)
            curveTo(287.667f, 608f, 300f, 604.333f, 311f, 597f)
            curveTo(322f, 589.667f, 331.667f, 580.667f, 340f, 570f)
            lineTo(383f, 520f)
            lineTo(577f, 520f)
            lineTo(620f, 570f)
            curveTo(628.333f, 580.667f, 638f, 589.667f, 649f, 597f)
            curveTo(660f, 604.333f, 672.333f, 608f, 686f, 608f)
            curveTo(701f, 608f, 713.333f, 602.833f, 723f, 592.5f)
            curveTo(732.667f, 582.167f, 737.333f, 570f, 737f, 556f)
            lineTo(710f, 424f)
            curveTo(708f, 413.333f, 702.833f, 404.5f, 694.5f, 397.5f)
            curveTo(686.167f, 390.5f, 676.333f, 387f, 665f, 387f)
            lineTo(295f, 387f)
            curveTo(283.667f, 387f, 273.833f, 390.5f, 265.5f, 397.5f)
            curveTo(257.167f, 404.5f, 252f, 413.333f, 250f, 424f)
            lineTo(223f, 556f)
            curveTo(222.667f, 570.667f, 227.333f, 583f, 237f, 593f)
            curveTo(246.667f, 603f, 259f, 608f, 274f, 608f)
            lineTo(274f, 608f)
            close()
            moveTo(340f, 540f)
            lineTo(340f, 495f)
            lineTo(385f, 495f)
            lineTo(385f, 465f)
            lineTo(340f, 465f)
            lineTo(340f, 420f)
            lineTo(310f, 420f)
            lineTo(310f, 465f)
            lineTo(265f, 465f)
            lineTo(265f, 495f)
            lineTo(310f, 495f)
            lineTo(310f, 540f)
            lineTo(340f, 540f)
            close()
            moveTo(610f, 520f)
            curveTo(617.667f, 520f, 624.167f, 517.333f, 629.5f, 512f)
            curveTo(634.833f, 506.667f, 637.5f, 500.167f, 637.5f, 492.5f)
            curveTo(637.5f, 484.833f, 634.833f, 478.333f, 629.5f, 473f)
            curveTo(624.167f, 467.667f, 617.667f, 465f, 610f, 465f)
            curveTo(602.333f, 465f, 595.833f, 467.667f, 590.5f, 473f)
            curveTo(585.167f, 478.333f, 582.5f, 484.833f, 582.5f, 492.5f)
            curveTo(582.5f, 500.167f, 585.167f, 506.667f, 590.5f, 512f)
            curveTo(595.833f, 517.333f, 602.333f, 520f, 610f, 520f)
            lineTo(610f, 520f)
            close()
            moveTo(660f, 470f)
            curveTo(667.667f, 470f, 674.167f, 467.333f, 679.5f, 462f)
            curveTo(684.833f, 456.667f, 687.5f, 450.167f, 687.5f, 442.5f)
            curveTo(687.5f, 434.833f, 684.833f, 428.333f, 679.5f, 423f)
            curveTo(674.167f, 417.667f, 667.667f, 415f, 660f, 415f)
            curveTo(652.333f, 415f, 645.833f, 417.667f, 640.5f, 423f)
            curveTo(635.167f, 428.333f, 632.5f, 434.833f, 632.5f, 442.5f)
            curveTo(632.5f, 450.167f, 635.167f, 456.667f, 640.5f, 462f)
            curveTo(645.833f, 467.333f, 652.333f, 470f, 660f, 470f)
            lineTo(660f, 470f)
            close()
        }
    }.build()

internal val AttachMoneyIcon: ImageVector
    get() = ImageVector.Builder(
        name = "AttachMoney",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 960f,
        viewportHeight = 960f,
    ).apply {
        path(fill = IconStroke) {
            // Material Symbols "attach_money" (rupee/dollar) Rounded
            moveTo(549f, 760f)
            lineTo(674f, 637f)
            lineTo(619f, 580f)
            lineTo(505f, 692f)
            lineTo(392f, 580f)
            lineTo(337f, 637f)
            lineTo(462f, 760f)
            lineTo(549f, 760f)
            close()
            moveTo(280f, 560f)
            lineTo(730f, 560f)
            lineTo(730f, 480f)
            lineTo(280f, 480f)
            lineTo(280f, 560f)
            close()
            moveTo(280f, 400f)
            lineTo(730f, 400f)
            lineTo(730f, 320f)
            lineTo(280f, 320f)
            lineTo(280f, 400f)
            close()
            moveTo(200f, 840f)
            curveTo(167f, 840f, 138.833f, 828.167f, 115.5f, 804.5f)
            curveTo(92.167f, 780.833f, 80.5f, 752.667f, 80.5f, 720f)
            lineTo(80.5f, 240f)
            curveTo(80.5f, 207.333f, 92.167f, 179.167f, 115.5f, 155.5f)
            curveTo(138.833f, 131.833f, 167f, 120f, 200f, 120f)
            lineTo(810f, 120f)
            curveTo(843f, 120f, 871.167f, 131.833f, 894.5f, 155.5f)
            curveTo(917.833f, 179.167f, 929.5f, 207.333f, 929.5f, 240f)
            lineTo(929.5f, 720f)
            curveTo(929.5f, 752.667f, 917.833f, 780.833f, 894.5f, 804.5f)
            curveTo(871.167f, 828.167f, 843f, 840f, 810f, 840f)
            lineTo(200f, 840f)
            close()
            moveTo(200f, 760f)
            lineTo(810f, 760f)
            curveTo(821f, 760f, 830.833f, 755.833f, 839.5f, 747.5f)
            curveTo(848.167f, 739.167f, 852.5f, 729.333f, 852.5f, 718f)
            lineTo(852.5f, 240f)
            curveTo(852.5f, 228.667f, 848.167f, 218.833f, 839.5f, 210.5f)
            curveTo(830.833f, 202.167f, 821f, 198f, 810f, 198f)
            lineTo(200f, 198f)
            curveTo(189f, 198f, 179.167f, 202.167f, 170.5f, 210.5f)
            curveTo(161.833f, 218.833f, 157.5f, 228.667f, 157.5f, 240f)
            lineTo(157.5f, 718f)
            curveTo(157.5f, 729.333f, 161.833f, 739.167f, 170.5f, 747.5f)
            curveTo(179.167f, 755.833f, 189f, 760f, 200f, 760f)
            lineTo(200f, 760f)
            close()
        }
    }.build()

internal val ShoppingCartIcon: ImageVector
    get() = ImageVector.Builder(
        name = "ShoppingCart",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 960f,
        viewportHeight = 960f,
    ).apply {
        path(fill = IconStroke) {
            // Material Symbols "shopping_cart" Rounded
            moveTo(280f, 880f)
            curveTo(258f, 880f, 239.167f, 872.167f, 223.5f, 856.5f)
            curveTo(207.833f, 840.833f, 200f, 822f, 200f, 800f)
            curveTo(200f, 778f, 207.833f, 759.167f, 223.5f, 743.5f)
            curveTo(239.167f, 727.833f, 258f, 720f, 280f, 720f)
            curveTo(302f, 720f, 320.833f, 727.833f, 336.5f, 743.5f)
            curveTo(352.167f, 759.167f, 360f, 778f, 360f, 800f)
            curveTo(360f, 822f, 352.167f, 840.833f, 336.5f, 856.5f)
            curveTo(320.833f, 872.167f, 302f, 880f, 280f, 880f)
            lineTo(280f, 880f)
            close()
            moveTo(680f, 880f)
            curveTo(658f, 880f, 639.167f, 872.167f, 623.5f, 856.5f)
            curveTo(607.833f, 840.833f, 600f, 822f, 600f, 800f)
            curveTo(600f, 778f, 607.833f, 759.167f, 623.5f, 743.5f)
            curveTo(639.167f, 727.833f, 658f, 720f, 680f, 720f)
            curveTo(702f, 720f, 720.833f, 727.833f, 736.5f, 743.5f)
            curveTo(752.167f, 759.167f, 760f, 778f, 760f, 800f)
            curveTo(760f, 822f, 752.167f, 840.833f, 736.5f, 856.5f)
            curveTo(720.833f, 872.167f, 702f, 880f, 680f, 880f)
            lineTo(680f, 880f)
            close()
            moveTo(246f, 240f)
            lineTo(343f, 440f)
            lineTo(664f, 440f)
            lineTo(780f, 240f)
            lineTo(246f, 240f)
            close()
            moveTo(208f, 160f)
            lineTo(840f, 160f)
            curveTo(870f, 160f, 892.5f, 172.833f, 907.5f, 198.5f)
            curveTo(922.5f, 224.167f, 923f, 250f, 909f, 276f)
            lineTo(792f, 478f)
            curveTo(784.667f, 490.667f, 775f, 500.167f, 763f, 506.5f)
            curveTo(751f, 512.833f, 738f, 516f, 724f, 516f)
            lineTo(374f, 516f)
            lineTo(320f, 620f)
            lineTo(760f, 620f)
            lineTo(760f, 700f)
            lineTo(280f, 700f)
            curveTo(250f, 700f, 227.167f, 687.5f, 212.5f, 662.5f)
            curveTo(197.833f, 637.5f, 197f, 612f, 210f, 586f)
            lineTo(280f, 456f)
            lineTo(160f, 200f)
            lineTo(80f, 200f)
            lineTo(80f, 120f)
            lineTo(210f, 120f)
            lineTo(208f, 160f)
            close()
        }
    }.build()

internal val DevicesIcon: ImageVector
    get() = ImageVector.Builder(
        name = "Devices",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 960f,
        viewportHeight = 960f,
    ).apply {
        path(fill = IconStroke) {
            // Material Symbols "devices" Rounded
            moveTo(120f, 840f)
            curveTo(87f, 840f, 58.8333f, 828.167f, 35.5f, 804.5f)
            curveTo(12.1667f, 780.833f, 0.5f, 752.667f, 0.5f, 720f)
            lineTo(0.5f, 240f)
            curveTo(0.5f, 207.333f, 12.1667f, 179.167f, 35.5f, 155.5f)
            curveTo(58.8333f, 131.833f, 87f, 120f, 120f, 120f)
            lineTo(440f, 120f)
            lineTo(440f, 198f)
            lineTo(120f, 198f)
            curveTo(109f, 198f, 99.1667f, 202.167f, 90.5f, 210.5f)
            curveTo(81.8333f, 218.833f, 77.5f, 228.667f, 77.5f, 240f)
            lineTo(77.5f, 720f)
            curveTo(77.5f, 731.333f, 81.8333f, 741.167f, 90.5f, 749.5f)
            curveTo(99.1667f, 757.833f, 109f, 762f, 120f, 762f)
            lineTo(440f, 762f)
            lineTo(440f, 840f)
            lineTo(120f, 840f)
            close()
            moveTo(560f, 840f)
            curveTo(542.667f, 840f, 528.167f, 834.167f, 516.5f, 822.5f)
            curveTo(504.833f, 810.833f, 499f, 796.333f, 499f, 779f)
            lineTo(499f, 181f)
            curveTo(499f, 163.667f, 504.833f, 149.167f, 516.5f, 137.5f)
            curveTo(528.167f, 125.833f, 542.667f, 120f, 560f, 120f)
            lineTo(840f, 120f)
            curveTo(857.333f, 120f, 871.833f, 125.833f, 883.5f, 137.5f)
            curveTo(895.167f, 149.167f, 901f, 163.667f, 901f, 181f)
            lineTo(901f, 779f)
            curveTo(901f, 796.333f, 895.167f, 810.833f, 883.5f, 822.5f)
            curveTo(871.833f, 834.167f, 857.333f, 840f, 840f, 840f)
            lineTo(560f, 840f)
            close()
            moveTo(577f, 762f)
            lineTo(823f, 762f)
            lineTo(823f, 198f)
            lineTo(577f, 198f)
            lineTo(577f, 762f)
            close()
            moveTo(577f, 762f)
            lineTo(577f, 198f)
            lineTo(577f, 762f)
            lineTo(577f, 762f)
            close()
        }
    }.build()

internal val AutoAwesomeIcon: ImageVector
    get() = ImageVector.Builder(
        name = "AutoAwesome",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 960f,
        viewportHeight = 960f,
    ).apply {
        path(fill = IconStroke) {
            // Material Symbols "auto_awesome" (sparkle) Rounded
            moveTo(450f, 840f)
            lineTo(450f, 640f)
            lineTo(250f, 640f)
            lineTo(250f, 560f)
            lineTo(450f, 560f)
            lineTo(450f, 360f)
            lineTo(530f, 360f)
            lineTo(530f, 560f)
            lineTo(730f, 560f)
            lineTo(730f, 640f)
            lineTo(530f, 640f)
            lineTo(530f, 840f)
            lineTo(450f, 840f)
            close()
            moveTo(170f, 560f)
            lineTo(170f, 480f)
            lineTo(330f, 480f)
            lineTo(330f, 560f)
            lineTo(170f, 560f)
            close()
            moveTo(650f, 560f)
            lineTo(650f, 480f)
            lineTo(810f, 480f)
            lineTo(810f, 560f)
            lineTo(650f, 560f)
            close()
            moveTo(450f, 320f)
            lineTo(450f, 160f)
            lineTo(530f, 160f)
            lineTo(530f, 320f)
            lineTo(450f, 320f)
            close()
        }
    }.build()

internal val MonitorHeartIcon: ImageVector
    get() = ImageVector.Builder(
        name = "MonitorHeart",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 960f,
        viewportHeight = 960f,
    ).apply {
        path(fill = IconStroke) {
            // Material Symbols "monitor_heart" Rounded
            moveTo(370f, 640f)
            lineTo(640f, 640f)
            lineTo(640f, 560f)
            lineTo(590f, 560f)
            lineTo(554f, 610f)
            lineTo(500f, 528f)
            lineTo(454f, 598f)
            lineTo(420f, 560f)
            lineTo(370f, 560f)
            lineTo(370f, 640f)
            close()
            moveTo(160f, 800f)
            curveTo(127f, 800f, 98.8333f, 788.167f, 75.5f, 764.5f)
            curveTo(52.1667f, 740.833f, 40.5f, 712.667f, 40.5f, 680f)
            lineTo(40.5f, 200f)
            curveTo(40.5f, 167.333f, 52.1667f, 139.167f, 75.5f, 115.5f)
            curveTo(98.8333f, 91.8333f, 127f, 80f, 160f, 80f)
            lineTo(800f, 80f)
            curveTo(833f, 80f, 861.167f, 91.8333f, 884.5f, 115.5f)
            curveTo(907.833f, 139.167f, 919.5f, 167.333f, 919.5f, 200f)
            lineTo(919.5f, 680f)
            curveTo(919.5f, 712.667f, 907.833f, 740.833f, 884.5f, 764.5f)
            curveTo(861.167f, 788.167f, 833f, 800f, 800f, 800f)
            lineTo(160f, 800f)
            close()
            moveTo(160f, 720f)
            lineTo(800f, 720f)
            curveTo(811f, 720f, 820.833f, 715.833f, 829.5f, 707.5f)
            curveTo(838.167f, 699.167f, 842.5f, 689.333f, 842.5f, 678f)
            lineTo(842.5f, 200f)
            curveTo(842.5f, 188.667f, 838.167f, 178.833f, 829.5f, 170.5f)
            curveTo(820.833f, 162.167f, 811f, 158f, 800f, 158f)
            lineTo(160f, 158f)
            curveTo(149f, 158f, 139.167f, 162.167f, 130.5f, 170.5f)
            curveTo(121.833f, 178.833f, 117.5f, 188.667f, 117.5f, 200f)
            lineTo(117.5f, 678f)
            curveTo(117.5f, 689.333f, 121.833f, 699.167f, 130.5f, 707.5f)
            curveTo(139.167f, 715.833f, 149f, 720f, 160f, 720f)
            lineTo(160f, 720f)
            close()
        }
    }.build()

internal val SpaceDashboardIcon: ImageVector
    get() = ImageVector.Builder(
        name = "SpaceDashboard",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 960f,
        viewportHeight = 960f,
    ).apply {
        path(fill = IconStroke) {
            // Material Symbols "space_dashboard" Rounded
            moveTo(520f, 360f)
            lineTo(840f, 360f)
            lineTo(840f, 160f)
            lineTo(520f, 160f)
            lineTo(520f, 360f)
            close()
            moveTo(120f, 560f)
            lineTo(440f, 560f)
            lineTo(440f, 160f)
            lineTo(120f, 160f)
            lineTo(120f, 560f)
            close()
            moveTo(520f, 800f)
            lineTo(840f, 800f)
            lineTo(840f, 440f)
            lineTo(520f, 440f)
            lineTo(520f, 800f)
            close()
            moveTo(120f, 800f)
            lineTo(440f, 800f)
            lineTo(440f, 640f)
            lineTo(120f, 640f)
            lineTo(120f, 800f)
            close()
            moveTo(80f, 880f)
            lineTo(80f, 80f)
            lineTo(920f, 80f)
            lineTo(920f, 880f)
            lineTo(80f, 880f)
            close()
        }
    }.build()

internal val ChatIcon: ImageVector
    get() = ImageVector.Builder(
        name = "Chat",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 960f,
        viewportHeight = 960f,
    ).apply {
        path(fill = IconStroke) {
            // Material Symbols "chat" Rounded (AutoMirrored.Rounded.Chat replacement)
            moveTo(240f, 720f)
            lineTo(160f, 800f)
            lineTo(160f, 240f)
            lineTo(160f, 240f)
            lineTo(800f, 240f)
            lineTo(800f, 720f)
            lineTo(800f, 720f)
            lineTo(240f, 720f)
            close()
            moveTo(206f, 840f)
            lineTo(332f, 714f)
            curveTo(335.667f, 710.333f, 340f, 707.5f, 345f, 705.5f)
            curveTo(350f, 703.5f, 355.333f, 702.5f, 361f, 702.5f)
            lineTo(760f, 702.5f)
            lineTo(760f, 280f)
            lineTo(200f, 280f)
            lineTo(200f, 762f)
            lineTo(200f, 762f)
            lineTo(200f, 840f)
            lineTo(206f, 840f)
            close()
            moveTo(160f, 840f)
            lineTo(160f, 240f)
            lineTo(160f, 240f)
            lineTo(160f, 762f)
            lineTo(160f, 762f)
            lineTo(160f, 840f)
            lineTo(160f, 840f)
            close()
            moveTo(120f, 920f)
            lineTo(120f, 240f)
            curveTo(120f, 218f, 127.833f, 199.167f, 143.5f, 183.5f)
            curveTo(159.167f, 167.833f, 178f, 160f, 200f, 160f)
            lineTo(800f, 160f)
            curveTo(822f, 160f, 840.833f, 167.833f, 856.5f, 183.5f)
            curveTo(872.167f, 199.167f, 880f, 218f, 880f, 240f)
            lineTo(880f, 720f)
            curveTo(880f, 742f, 872.167f, 760.833f, 856.5f, 776.5f)
            curveTo(840.833f, 792.167f, 822f, 800f, 800f, 800f)
            lineTo(350f, 800f)
            lineTo(120f, 920f)
            lineTo(120f, 920f)
            close()
        }
    }.build()

internal val SortIcon: ImageVector
    get() = ImageVector.Builder(
        name = "Sort",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 960f,
        viewportHeight = 960f,
    ).apply {
        path(fill = IconStroke) {
            // Material Symbols "sort" Rounded (AutoMirrored replacement)
            moveTo(120f, 720f)
            lineTo(120f, 640f)
            lineTo(520f, 640f)
            lineTo(520f, 720f)
            lineTo(120f, 720f)
            close()
            moveTo(120f, 520f)
            lineTo(120f, 440f)
            lineTo(720f, 440f)
            lineTo(720f, 520f)
            lineTo(120f, 520f)
            close()
            moveTo(120f, 320f)
            lineTo(120f, 240f)
            lineTo(920f, 240f)
            lineTo(920f, 320f)
            lineTo(120f, 320f)
            close()
        }
    }.build()

internal val OpenInFullIcon: ImageVector
    get() = ImageVector.Builder(
        name = "OpenInFull",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 960f,
        viewportHeight = 960f,
    ).apply {
        path(fill = IconStroke) {
            // Material Symbols "open_in_full" Rounded
            moveTo(120f, 840f)
            lineTo(120f, 720f)
            lineTo(240f, 720f)
            lineTo(240f, 800f)
            lineTo(120f, 840f)
            close()
            moveTo(720f, 840f)
            lineTo(720f, 720f)
            lineTo(840f, 720f)
            lineTo(840f, 840f)
            lineTo(720f, 840f)
            close()
            moveTo(120f, 240f)
            lineTo(120f, 120f)
            lineTo(240f, 120f)
            lineTo(240f, 240f)
            lineTo(120f, 240f)
            close()
            moveTo(720f, 240f)
            lineTo(720f, 120f)
            lineTo(840f, 120f)
            lineTo(840f, 240f)
            lineTo(720f, 240f)
            close()
        }
    }.build()

internal val OpenWithIcon: ImageVector
    get() = ImageVector.Builder(
        name = "OpenWith",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 960f,
        viewportHeight = 960f,
    ).apply {
        path(fill = IconStroke) {
            // Material Symbols "open_with" Rounded
            moveTo(280f, 840f)
            curveTo(247f, 840f, 218.833f, 828.167f, 195.5f, 804.5f)
            curveTo(172.167f, 780.833f, 160.5f, 752.667f, 160.5f, 720f)
            lineTo(160.5f, 240f)
            curveTo(160.5f, 207.333f, 172.167f, 179.167f, 195.5f, 155.5f)
            curveTo(218.833f, 131.833f, 247f, 120f, 280f, 120f)
            lineTo(760f, 120f)
            curveTo(793f, 120f, 821.167f, 131.833f, 844.5f, 155.5f)
            curveTo(867.833f, 179.167f, 879.5f, 207.333f, 879.5f, 240f)
            lineTo(879.5f, 720f)
            curveTo(879.5f, 752.667f, 867.833f, 780.833f, 844.5f, 804.5f)
            curveTo(821.167f, 828.167f, 793f, 840f, 760f, 840f)
            lineTo(280f, 840f)
            close()
            moveTo(280f, 760f)
            lineTo(760f, 760f)
            curveTo(771f, 760f, 780.833f, 755.833f, 789.5f, 747.5f)
            curveTo(798.167f, 739.167f, 802.5f, 729.333f, 802.5f, 718f)
            lineTo(802.5f, 240f)
            curveTo(802.5f, 228.667f, 798.167f, 218.833f, 789.5f, 210.5f)
            curveTo(780.833f, 202.167f, 771f, 198f, 760f, 198f)
            lineTo(280f, 198f)
            curveTo(269f, 198f, 259.167f, 202.167f, 250.5f, 210.5f)
            curveTo(241.833f, 218.833f, 237.5f, 228.667f, 237.5f, 240f)
            lineTo(237.5f, 718f)
            curveTo(237.5f, 729.333f, 241.833f, 739.167f, 250.5f, 747.5f)
            curveTo(259.167f, 755.833f, 269f, 760f, 280f, 760f)
            lineTo(280f, 760f)
            close()
        }
    }.build()

internal val SwapHorizIcon: ImageVector
    get() = ImageVector.Builder(
        name = "SwapHoriz",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 960f,
        viewportHeight = 960f,
    ).apply {
        path(fill = IconStroke) {
            // Material Symbols "swap_horiz" Rounded
            moveTo(280f, 800f)
            lineTo(80f, 600f)
            lineTo(280f, 400f)
            lineTo(337f, 457f)
            lineTo(234f, 560f)
            lineTo(880f, 560f)
            lineTo(880f, 640f)
            lineTo(234f, 640f)
            lineTo(337f, 743f)
            lineTo(280f, 800f)
            close()
            moveTo(680f, 400f)
            lineTo(623f, 343f)
            lineTo(726f, 240f)
            lineTo(80f, 240f)
            lineTo(80f, 160f)
            lineTo(726f, 160f)
            lineTo(623f, 57f)
            lineTo(680f, 0f)
            lineTo(880f, 200f)
            lineTo(680f, 400f)
            close()
        }
    }.build()

internal val SwapVertIcon: ImageVector
    get() = ImageVector.Builder(
        name = "SwapVert",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 960f,
        viewportHeight = 960f,
    ).apply {
        path(fill = IconStroke) {
            // Material Symbols "swap_vert" Rounded
            moveTo(320f, 680f)
            lineTo(120f, 480f)
            lineTo(320f, 280f)
            lineTo(377f, 337f)
            lineTo(274f, 440f)
            lineTo(686f, 440f)
            lineTo(583f, 337f)
            lineTo(640f, 280f)
            lineTo(840f, 480f)
            lineTo(640f, 680f)
            lineTo(583f, 623f)
            lineTo(686f, 520f)
            lineTo(274f, 520f)
            lineTo(377f, 623f)
            lineTo(320f, 680f)
            close()
        }
    }.build()

internal val AppsIcon: ImageVector
    get() = ImageVector.Builder(
        name = "Apps",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 960f,
        viewportHeight = 960f,
    ).apply {
        path(fill = IconStroke) {
            // Material Symbols "apps" Rounded
            moveTo(200f, 840f)
            curveTo(167f, 840f, 138.833f, 828.167f, 115.5f, 804.5f)
            curveTo(92.1667f, 780.833f, 80.5f, 752.667f, 80.5f, 720f)
            lineTo(80.5f, 240f)
            curveTo(80.5f, 207.333f, 92.1667f, 179.167f, 115.5f, 155.5f)
            curveTo(138.833f, 131.833f, 167f, 120f, 200f, 120f)
            lineTo(760f, 120f)
            curveTo(793f, 120f, 821.167f, 131.833f, 844.5f, 155.5f)
            curveTo(867.833f, 179.167f, 879.5f, 207.333f, 879.5f, 240f)
            lineTo(879.5f, 720f)
            curveTo(879.5f, 752.667f, 867.833f, 780.833f, 844.5f, 804.5f)
            curveTo(821.167f, 828.167f, 793f, 840f, 760f, 840f)
            lineTo(200f, 840f)
            close()
            moveTo(200f, 760f)
            lineTo(760f, 760f)
            curveTo(771f, 760f, 780.833f, 755.833f, 789.5f, 747.5f)
            curveTo(798.167f, 739.167f, 802.5f, 729.333f, 802.5f, 718f)
            lineTo(802.5f, 240f)
            curveTo(802.5f, 228.667f, 798.167f, 218.833f, 789.5f, 210.5f)
            curveTo(780.833f, 202.167f, 771f, 198f, 760f, 198f)
            lineTo(200f, 198f)
            curveTo(189f, 198f, 179.167f, 202.167f, 170.5f, 210.5f)
            curveTo(161.833f, 218.833f, 157.5f, 228.667f, 157.5f, 240f)
            lineTo(157.5f, 718f)
            curveTo(157.5f, 729.333f, 161.833f, 739.167f, 170.5f, 747.5f)
            curveTo(179.167f, 755.833f, 189f, 760f, 200f, 760f)
            lineTo(200f, 760f)
            close()
        }
    }.build()

internal val CategoryIcon: ImageVector
    get() = ImageVector.Builder(
        name = "Category",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 960f,
        viewportHeight = 960f,
    ).apply {
        path(fill = IconStroke) {
            // Material Symbols "category" Rounded
            moveTo(200f, 440f)
            lineTo(440f, 440f)
            lineTo(440f, 160f)
            lineTo(200f, 160f)
            lineTo(200f, 440f)
            close()
            moveTo(520f, 440f)
            lineTo(800f, 440f)
            lineTo(800f, 160f)
            lineTo(520f, 160f)
            lineTo(520f, 440f)
            close()
            moveTo(200f, 800f)
            lineTo(440f, 800f)
            lineTo(440f, 520f)
            lineTo(200f, 520f)
            lineTo(200f, 800f)
            close()
            moveTo(520f, 800f)
            lineTo(800f, 800f)
            lineTo(800f, 520f)
            lineTo(520f, 520f)
            lineTo(520f, 800f)
            close()
        }
    }.build()

internal val PlayCircleIcon: ImageVector
    get() = ImageVector.Builder(
        name = "PlayCircle",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 960f,
        viewportHeight = 960f,
    ).apply {
        path(fill = IconStroke) {
            // Material Symbols "play_circle" Rounded
            moveTo(383f, 650f)
            lineTo(650f, 480f)
            lineTo(383f, 310f)
            lineTo(383f, 650f)
            close()
            moveTo(480f, 880f)
            curveTo(425f, 880f, 373.333f, 869.5f, 325f, 848.5f)
            curveTo(276.667f, 827.5f, 234.5f, 799f, 198.5f, 763f)
            curveTo(162.5f, 727f, 134f, 684.833f, 113f, 636.5f)
            curveTo(92f, 588.167f, 81.5f, 536.5f, 81.5f, 481.5f)
            curveTo(81.5f, 426.5f, 92f, 374.833f, 113f, 326.5f)
            curveTo(134f, 278.167f, 162.5f, 236f, 198.5f, 200f)
            curveTo(234.5f, 164f, 276.667f, 135.5f, 325f, 114.5f)
            curveTo(373.333f, 93.5f, 425f, 83f, 480f, 83f)
            curveTo(535f, 83f, 586.667f, 93.5f, 635f, 114.5f)
            curveTo(683.333f, 135.5f, 725.5f, 164f, 761.5f, 200f)
            curveTo(797.5f, 236f, 826f, 278.167f, 847f, 326.5f)
            curveTo(868f, 374.833f, 878.5f, 426.5f, 878.5f, 481.5f)
            curveTo(878.5f, 536.5f, 868f, 588.167f, 847f, 636.5f)
            curveTo(826f, 684.833f, 797.5f, 727f, 761.5f, 763f)
            curveTo(725.5f, 799f, 683.333f, 827.5f, 635f, 848.5f)
            curveTo(586.667f, 869.5f, 535f, 880f, 480f, 880f)
            close()
        }
    }.build()

internal val WorkIcon: ImageVector
    get() = ImageVector.Builder(
        name = "Work",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 960f,
        viewportHeight = 960f,
    ).apply {
        path(fill = IconStroke) {
            // Material Symbols "work" Rounded
            moveTo(160f, 800f)
            curveTo(127f, 800f, 98.8333f, 788.167f, 75.5f, 764.5f)
            curveTo(52.1667f, 740.833f, 40.5f, 712.667f, 40.5f, 680f)
            lineTo(40.5f, 360f)
            curveTo(40.5f, 327.333f, 52.1667f, 299.167f, 75.5f, 275.5f)
            curveTo(98.8333f, 251.833f, 127f, 240f, 160f, 240f)
            lineTo(320f, 240f)
            lineTo(320f, 160f)
            curveTo(320f, 127.333f, 331.667f, 99.1667f, 355f, 75.5f)
            curveTo(378.333f, 51.8333f, 406.5f, 40f, 439.5f, 40f)
            lineTo(519.5f, 40f)
            curveTo(552.5f, 40f, 580.667f, 51.8333f, 604f, 75.5f)
            curveTo(627.333f, 99.1667f, 639f, 127.333f, 639f, 160f)
            lineTo(639f, 240f)
            lineTo(799f, 240f)
            curveTo(832f, 240f, 860.167f, 251.833f, 883.5f, 275.5f)
            curveTo(906.833f, 299.167f, 918.5f, 327.333f, 918.5f, 360f)
            lineTo(918.5f, 680f)
            curveTo(918.5f, 712.667f, 906.833f, 740.833f, 883.5f, 764.5f)
            curveTo(860.167f, 788.167f, 832f, 800f, 799f, 800f)
            lineTo(160f, 800f)
            close()
            moveTo(160f, 720f)
            lineTo(799f, 720f)
            curveTo(809f, 720f, 817.833f, 716.167f, 825.5f, 708.5f)
            curveTo(833.167f, 700.833f, 837f, 691.667f, 837f, 681f)
            lineTo(837f, 360f)
            curveTo(837f, 349.333f, 833.167f, 340.167f, 825.5f, 332.5f)
            curveTo(817.833f, 324.833f, 809f, 321f, 799f, 321f)
            lineTo(160f, 321f)
            curveTo(150f, 321f, 141.167f, 324.833f, 133.5f, 332.5f)
            curveTo(125.833f, 340.167f, 122f, 349.333f, 122f, 360f)
            lineTo(122f, 681f)
            curveTo(122f, 691.667f, 125.833f, 700.833f, 133.5f, 708.5f)
            curveTo(141.167f, 716.167f, 150f, 720f, 160f, 720f)
            lineTo(160f, 720f)
            close()
        }
    }.build()