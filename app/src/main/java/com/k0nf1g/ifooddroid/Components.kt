package com.k0nf1g.ifooddroid

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.util.Locale

val BR: Locale = Locale("pt", "BR")
private val moeda: NumberFormat = NumberFormat.getCurrencyInstance(BR)
fun Double.reais(): String = moeda.format(this)
fun Double.um(): String = String.format(BR, "%.1f", this)
val dataFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

fun String.toNum(): Double? = trim().replace(',', '.').toDoubleOrNull()
fun Double.toInput(): String = if (this == 0.0) "" else
    (if (this % 1.0 == 0.0) this.toLong().toString() else this.toString()).replace('.', ',')

fun horasMin(h: Double): String {
    val m = (h * 60).toLong()
    return String.format(BR, "%dh%02d", m / 60, m % 60)
}

/** Bloco de fundo levemente mais claro que o asfalto. */
@Composable
fun Bloco(modifier: Modifier = Modifier, padding: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(AsfaltoClaro)
            .padding(padding),
        content = content
    )
}

/** Um número com legenda, sem moldura. */
@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier, color: Color? = null) {
    Column(modifier) {
        Text(value, style = Painel, fontSize = 24.sp, color = color ?: Branco, maxLines = 1)
        Text(label, fontSize = 12.sp, color = Neblina)
    }
}

/** Linha de números separada por traços verticais, como um painel. */
@Composable
fun StatRow(vararg items: Triple<String, String, Color?>) {
    Bloco(padding = 14.dp) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            items.forEachIndexed { i, (l, v, c) ->
                if (i > 0) {
                    Box(Modifier.padding(horizontal = 10.dp).width(1.dp).fillMaxHeight().background(Faixa))
                }
                Stat(l, v, Modifier.weight(1f), c)
            }
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text, style = Painel, fontSize = 20.sp, color = Branco,
        modifier = Modifier.padding(top = 14.dp, bottom = 2.dp)
    )
}

@Composable
fun Line(left: String, right: String, bold: Boolean = false, rightColor: Color? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(left, Modifier.weight(1f), color = if (bold) Branco else Neblina,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal)
        Text(
            right, style = Painel, fontSize = if (bold) 19.sp else 17.sp,
            color = rightColor ?: Branco
        )
    }
}

@Composable
fun GoalBar(label: String, atual: Double, meta: Double) {
    val pct = if (meta > 0) (atual / meta).coerceIn(0.0, 1.0) else 0.0
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(label, Modifier.weight(1f), color = Neblina, fontSize = 14.sp)
            Text(atual.reais(), style = Painel, fontSize = 17.sp, color = if (pct >= 1.0) Lucro else Branco)
            Text(" de ${meta.reais()}", color = Neblina, fontSize = 13.sp)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Faixa)) {
            Box(
                Modifier.fillMaxWidth(pct.toFloat()).fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (pct >= 1.0) Lucro else Poste)
            )
        }
    }
}

/**
 * O "velocímetro": arco de 240° que enche até a meta.
 * É o elemento principal da tela Online.
 */
@Composable
fun Gauge(
    progress: Double,
    big: String,
    small: String,
    caption: String,
    modifier: Modifier = Modifier,
    size: Dp = 260.dp
) {
    val p = progress.coerceIn(0.0, 1.0).toFloat()
    val cor = if (progress >= 1.0) Lucro else Poste
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 18.dp.toPx()
            val inset = stroke / 2 + 4.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            drawArc(Faixa, 150f, 240f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            if (p > 0f) {
                drawArc(cor, 150f, 240f * p, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            // marcas a cada 25%
            val r = arcSize.width / 2
            val c = Offset(this.size.width / 2, this.size.height / 2)
            for (i in 0..4) {
                val ang = Math.toRadians(150.0 + 60.0 * i)
                val r1 = r - stroke * 1.2f
                val r2 = r - stroke * 0.85f
                drawLine(
                    Neblina,
                    Offset(c.x + (r1 * Math.cos(ang)).toFloat(), c.y + (r1 * Math.sin(ang)).toFloat()),
                    Offset(c.x + (r2 * Math.cos(ang)).toFloat(), c.y + (r2 * Math.sin(ang)).toFloat()),
                    strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(big, style = Painel, fontSize = 52.sp, color = Branco)
            Text(small, style = Painel, fontSize = 20.sp, color = cor)
            Spacer(Modifier.height(4.dp))
            Text(caption, fontSize = 13.sp, color = Neblina, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun NumField(label: String, value: String, integer: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || (!integer && (it == ',' || it == '.')) }) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (integer) KeyboardType.Number else KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth()
    )
}

/** Slider com título e valor à direita, para o simulador. */
@Composable
fun SliderField(
    label: String,
    shown: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onChange: (Float) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), color = Neblina, fontSize = 14.sp)
            Text(shown, style = Painel, fontSize = 18.sp, color = Branco)
        }
        Slider(
            value = value, onValueChange = onChange, valueRange = range, steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = Poste, activeTrackColor = Poste,
                inactiveTrackColor = Faixa, activeTickColor = PosteEscuro, inactiveTickColor = Neblina
            )
        )
    }
}
