package com.ethan.orbitlab.ui.roleplay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ethan.orbitlab.data.roleplay.MundoRepository
import com.ethan.orbitlab.data.roleplay.PropostaSistema
import com.ethan.orbitlab.data.roleplay.Sistema
import com.ethan.orbitlab.data.roleplay.aplicarPropostaSistema
import com.ethan.orbitlab.data.roleplay.descartarPropostaSistema
import com.ethan.orbitlab.data.roleplay.propostasSistema
import com.ethan.orbitlab.data.roleplay.relendoSistema
import com.ethan.orbitlab.data.roleplay.relerSistema
import com.ethan.orbitlab.data.roleplay.sistemaPendente
import com.ethan.orbitlab.data.roleplay.temSistema
import com.ethan.orbitlab.ui.theme.OrbitTokens

/** Azul das telas do Sistema: só no fio e no símbolo, a base segue grafite. */
private val AzulSistema = Color(0xFF8FB8E0)

private fun simbolo(t: Sistema.Tipo) = when (t) {
    Sistema.Tipo.MISSAO_NOVA -> "◇"
    Sistema.Tipo.MISSAO_FEITA -> "◆"
    Sistema.Tipo.MISSAO_FALHOU -> "✕"
    Sistema.Tipo.RECOMPENSA, Sistema.Tipo.PONTOS -> "✦"
    Sistema.Tipo.RUMOR -> "〰"
    Sistema.Tipo.OUTRO -> "▫"
}

private fun corDe(t: Sistema.Tipo) = when (t) {
    Sistema.Tipo.MISSAO_FALHOU -> VermelhoSuave
    Sistema.Tipo.RECOMPENSA, Sistema.Tipo.PONTOS -> Perola
    else -> AzulSistema
}

/** «CONHEÇA O CAMPUS» → «Conheça o campus»; texto normal fica como está. */
private fun semGrito(x: String): String {
    val letras = x.filter { it.isLetter() }
    return if (letras.length > 3 && letras.all { it.isUpperCase() }) x.lowercase().replaceFirstChar { it.uppercase() } else x
}

/** Avisos seguidos do Sistema na cena, num cartão só: missão, recompensa, rumor. */
@Composable
internal fun CartaoAvisos(avisos: List<Sistema.Aviso>) {
    val forma = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(OrbitTokens.graphiteSurf)
            .border(1.dp, AzulSistema.copy(alpha = 0.28f), forma)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        avisos.forEach { a ->
            Row(verticalAlignment = Alignment.Top) {
                Text(simbolo(a.tipo), color = corDe(a.tipo), fontSize = 15.sp, modifier = Modifier.width(26.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        a.rotulo, color = corDe(a.tipo), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                    )
                    if (a.texto.isNotBlank()) {
                        val missao = a.tipo == Sistema.Tipo.MISSAO_NOVA || a.tipo == Sistema.Tipo.MISSAO_FEITA || a.tipo == Sistema.Tipo.MISSAO_FALHOU
                        Text(semGrito(a.texto), color = OrbitTokens.textHiN, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = if (missao) FontWeight.Medium else FontWeight.Normal)
                    }
                }
            }
        }
    }
}

/** No painel «Você agora»: contadores, missões e o convite pra conferir pontos antigos. */
@Composable
internal fun SecaoSistema(mundoId: String) {
    val mundos by MundoRepository.mundos.collectAsState()
    val todos by Sistema.dados.collectAsState()
    val relendo by MundoRepository.relendoSistema.collectAsState()
    val propostas by MundoRepository.propostasSistema.collectAsState()
    val mundo = mundos.firstOrNull { it.id == mundoId } ?: return
    if (!MundoRepository.temSistema(mundo)) return
    val d = todos[mundoId] ?: Sistema.Dados()
    val pendente = remember(d.conferido, mundo) { MundoRepository.sistemaPendente(mundoId) }
    val ocupado = mundoId in relendo
    var verTudo by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TituloSecao("Sistema")
        if (pendente) {
            CartaoGrupo {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Pontos antigos sem conferir", color = OrbitTokens.textHiN, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "A história já dava pontos antes de o app contar. Releia a história e confirme quanto você tem.",
                        color = OrbitTokens.textMidN, fontSize = 12.5.sp, lineHeight = 17.sp,
                    )
                }
            }
        }
        if (d.pontos.isNotEmpty()) {
            CartaoGrupo {
                d.pontos.entries.forEachIndexed { i, (nome, n) ->
                    if (i > 0) FioGrupo()
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(nome, color = OrbitTokens.textHiN, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text("$n", color = Perola, fontSize = 20.sp, fontFamily = FontFamily.Serif)
                    }
                }
            }
        }
        val encerradas = d.encerradas.asReversed()
        val mostrar = d.ativas.asReversed() + if (verTudo) encerradas else encerradas.take(3)
        if (mostrar.isEmpty()) {
            Text("Nenhuma missão ainda. Elas aparecem aqui quando o Sistema der uma.", color = OrbitTokens.textLowN, fontSize = 12.sp, lineHeight = 17.sp)
        } else {
            CartaoGrupo {
                mostrar.forEachIndexed { i, m ->
                    if (i > 0) FioGrupo()
                    LinhaMissao(m, d.extrato)
                }
            }
        }
        Row {
            if (encerradas.size > 3) {
                TextButton(onClick = { verTudo = !verTudo }) {
                    Text(if (verTudo) "Ver menos" else "Ver todas (${d.missoes.size})", color = OrbitTokens.textMidN, fontSize = 13.sp)
                }
            }
            TextButton(onClick = { MundoRepository.relerSistema(mundoId) }, enabled = !ocupado) {
                Text(if (ocupado) "Relendo a história…" else "Reler a história", color = if (ocupado) OrbitTokens.textLowN else Perola, fontSize = 13.sp)
            }
        }
    }
    propostas[mundoId]?.let { DialogoPontos(mundoId, it) }
}

@Composable
private fun LinhaMissao(m: Sistema.Missao, extrato: List<Sistema.Lancamento>) {
    val tipo = when (m.situacao) {
        Sistema.FEITA -> Sistema.Tipo.MISSAO_FEITA
        Sistema.FALHOU -> Sistema.Tipo.MISSAO_FALHOU
        else -> Sistema.Tipo.MISSAO_NOVA
    }
    val ganhou = extrato.filter { it.quanto > 0 && Sistema.mesmo(it.motivo, m.titulo) }.joinToString(", ") { "+${it.quanto} ${it.nome}" }
    val detalhe = listOf(
        when (m.situacao) { Sistema.FEITA -> "Concluída"; Sistema.FALHOU -> "Falhou"; else -> "Em andamento" },
        ganhou.ifBlank { semGrito(m.recompensa) },
    ).filter { it.isNotBlank() }.joinToString(" · ")
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.Top) {
        Text(simbolo(tipo), color = corDe(tipo), fontSize = 14.sp, modifier = Modifier.width(24.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(m.titulo, color = if (m.situacao == Sistema.ATIVA) OrbitTokens.textHiN else OrbitTokens.textMidN, fontSize = 14.sp, lineHeight = 19.sp)
            Text(detalhe, color = OrbitTokens.textLowN, fontSize = 12.sp, lineHeight = 16.sp)
        }
    }
}

/** «Quanto você tem?»: os totais da releitura, com − e + pra corrigir antes de valer. */
@Composable
private fun DialogoPontos(mundoId: String, p: PropostaSistema) {
    var totais by remember(p) { mutableStateOf(p.itens.associate { it.nome to it.total }) }
    AlertDialog(
        onDismissRequest = { MundoRepository.descartarPropostaSistema(mundoId) },
        containerColor = OrbitTokens.graphiteRaised,
        title = { Text("Seus pontos", color = OrbitTokens.textHiN) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (p.itens.isEmpty()) "Não achei pontos na história. As missões encontradas ficam guardadas quando você confirmar."
                    else "É o que a história mostra. Corrija o que estiver errado antes de confirmar.",
                    color = OrbitTokens.textMidN, fontSize = 13.sp, lineHeight = 18.sp,
                )
                p.itens.forEach { i ->
                    val n = totais[i.nome] ?: 0
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(i.nome, color = OrbitTokens.textHiN, fontSize = 15.sp)
                            if (i.pelaLeitura != null && i.pelaLeitura != i.total) {
                                Text("A IA, lendo a história, contou ${i.pelaLeitura}", color = OrbitTokens.textLowN, fontSize = 11.5.sp, lineHeight = 15.sp)
                            }
                        }
                        IconButton(onClick = { totais = totais + (i.nome to (n - 1).coerceAtLeast(0)) }, enabled = n > 0) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Diminuir ${i.nome}", tint = OrbitTokens.textMidN, modifier = Modifier.size(18.dp))
                        }
                        Text("$n", color = Perola, fontSize = 22.sp, fontFamily = FontFamily.Serif)
                        IconButton(onClick = { totais = totais + (i.nome to n + 1) }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Aumentar ${i.nome}", tint = Perola, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                val feitas = p.dados.missoes.count { it.situacao == Sistema.FEITA }
                if (p.dados.missoes.isNotEmpty()) {
                    Text("Missões: $feitas concluída(s), ${p.dados.ativas.size} em andamento.", color = OrbitTokens.textMidN, fontSize = 13.sp)
                }
                Text(
                    "O dinheiro do banco não muda aqui." + if (p.semIA) " A IA não respondeu: contei só os avisos escritos na cena." else "",
                    color = OrbitTokens.textLowN, fontSize = 12.sp, lineHeight = 16.sp,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { MundoRepository.aplicarPropostaSistema(mundoId, totais) }) { Text("Confirmar", color = Perola) }
        },
        dismissButton = {
            TextButton(onClick = { MundoRepository.descartarPropostaSistema(mundoId) }) { Text("Agora não", color = OrbitTokens.textMidN) }
        },
    )
}
