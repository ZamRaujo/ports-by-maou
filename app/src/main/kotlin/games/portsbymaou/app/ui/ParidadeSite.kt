package games.portsbymaou.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import games.portsbymaou.core.Catalog
import games.portsbymaou.core.Game
import java.text.Normalizer

/**
 * Paridade com o site Ports Android (fase 1 de mecânicas, 31/12/2026):
 * atalhos de categoria na busca, índice A–Z com contagem, caminho de volta +
 * compartilhar/copiar link no detalhe e perguntas frequentes em acordeões.
 * Do jeito que está no site, encontrado igualmente no aplicativo.
 */

private fun semAcento(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

fun slugDoPorte(nome: String): String =
    semAcento(nome).replace(Regex("[^a-z0-9]+"), "-").trim('-')

fun linkDoPorteNoSite(game: Game): String =
    "https://ports-android.pages.dev/?porte=" + slugDoPorte(game.name)

/** Atalhos de categoria quando a busca está focada e vazia, como no painel do site. */
@Composable
fun AtalhosCategoria(onGenero: (String) -> Unit) {
    val generos = listOf("RPG", "Ação", "Tiro", "Corrida", "Plataforma", "Terror", "Luta", "Estratégia")
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        Text("CATEGORIAS", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = AccentSoft)
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            generos.forEach { g -> Tag(g, onClick = { onGenero(g) }) }
        }
    }
}

/** Índice A–Z com contagem por letra; tocar numa letra abre a lista dela. */
@Composable
fun IndiceAZ(catalog: Catalog, onOpen: (String) -> Unit) {
    val porLetra = remember(catalog) {
        (catalog.games + catalog.radar).groupBy { game ->
            val limpo = semAcento(game.name).dropWhile { !it.isLetterOrDigit() }
            val letra = limpo.firstOrNull()?.uppercaseChar() ?: '#'
            if (letra in 'A'..'Z') letra else '#'
        }
    }
    var aberta by remember { mutableStateOf<Char?>(null) }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("A–Z:", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = AccentSoft)
        ('A'..'Z').forEach { letra ->
            val n = porLetra[letra]?.size ?: 0
            val shape = RoundedCornerShape(12.dp)
            Column(
                Modifier.clip(shape)
                    .background(if (n == 0) CardBg.copy(alpha = 0.4f) else CardBg)
                    .then(if (n > 0) Modifier.padFocus(shape).clickable { aberta = letra } else Modifier)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    letra.toString(), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold,
                    color = if (n == 0) Muted else Color.White,
                )
                Text(n.toString(), fontSize = 10.sp, color = Muted)
            }
        }
    }
    aberta?.let { letra ->
        val itens = remember(letra, catalog) {
            (porLetra[letra] ?: emptyList()).sortedBy { semAcento(it.name) }
        }
        AlertDialog(
            onDismissRequest = { aberta = null },
            title = { Text("Portes com a letra $letra (${itens.size})") },
            text = {
                LazyColumn(Modifier.height(420.dp)) {
                    items(itens, key = { it.id }) { game ->
                        Text(
                            game.name, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.fillMaxWidth()
                                .padFocus(RoundedCornerShape(10.dp))
                                .clickable { aberta = null; onOpen(game.id) }
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { aberta = null }) { Text("Fechar") }
            },
        )
    }
}

/** Caminho de volta + Compartilhar/Copiar link do detalhe, como no site. */
@Composable
fun CaminhoECompartilhar(game: Game) {
    val context = LocalContext.current
    val link = linkDoPorteNoSite(game)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Início › Lista de portes › ${game.name}",
            fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Muted,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GradientButton("Compartilhar", {
                val envio = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, game.name)
                    putExtra(Intent.EXTRA_TEXT, "${game.name}\n$link")
                }
                runCatching {
                    context.startActivity(Intent.createChooser(envio, "Compartilhar porte"))
                }
            })
            GradientButton("Copiar link", {
                val area = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                area?.setPrimaryClip(ClipData.newPlainText("Link do porte", link))
                Toast.makeText(context, "Link copiado", Toast.LENGTH_SHORT).show()
            })
        }
    }
}

/** Ponto indicador dos salvos, como no menu do site. */
@Composable
fun PontoSalvos(quantidade: Int) {
    if (quantidade <= 0) return
    Box(
        Modifier.size(9.dp).clip(CircleShape).background(Color(0xFFFB923C)),
    )
}

private val PERGUNTAS = listOf(
    "O que é um porte Android?" to
        "É um projeto que faz um jogo de outra plataforma rodar no Android, geralmente por recompilação, decompilação ou camada de compatibilidade. Cada porte mostra o estado do projeto e o que você precisa ter.",
    "O jogo vem junto com o porte?" to
        "Na regra de quase todos, não: o porte é grátis, mas sem o jogo dentro. Você usa os arquivos da sua cópia original. Jogo embutido não ganha link aqui.",
    "Por que o botão é “Link do projeto” e não baixar?" to
        "Porque a fonte segura é a página oficial do projeto. É lá que ficam as versões, as instruções e os avisos do autor. Não baixe APK de terceiros.",
    "Meu celular aguenta?" to
        "Cada porte mostra a exigência e os requisitos no detalhe. Confira também os alertas antes de tentar.",
    "O que é o Radar MAOU?" to
        "São projetos que ainda não são porte Android, mas estão no radar. Se um deles virar porte, sobe para a lista principal.",
    "Como salvo um porte para ver depois?" to
        "Toque no coração no detalhe do porte. Os salvos ficam guardados só neste aparelho, sem conta, e aparecem em Jogos salvos.",
    "Um link não abre. E agora?" to
        "Links mortos ficam sinalizados, sem botão e sem espelhos. A lista segue sendo atualizada e o porte volta a ter botão quando o projeto confirmar o endereço.",
)

/** Perguntas frequentes em acordeões, as mesmas do site. */
@Composable
fun PerguntasFrequentes() {
    var aberta by remember { mutableStateOf<Int?>(null) }
    Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
        PERGUNTAS.forEachIndexed { i, (pergunta, resposta) ->
            val shape = RoundedCornerShape(12.dp)
            Row(
                Modifier.fillMaxWidth().clip(shape).padFocus(shape)
                    .clickable { aberta = if (aberta == i) null else i }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    pergunta, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                )
                Text(if (aberta == i) "▾" else "▸", fontSize = 16.sp, color = AccentSoft)
            }
            if (aberta == i) {
                Text(resposta, fontSize = 14.sp, color = Muted, modifier = Modifier.padding(bottom = 14.dp))
            }
        }
    }
}
