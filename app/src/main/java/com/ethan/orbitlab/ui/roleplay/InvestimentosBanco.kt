package com.ethan.orbitlab.ui.roleplay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ethan.orbitlab.data.roleplay.Investimentos
import com.ethan.orbitlab.data.roleplay.MundoRepository
import com.ethan.orbitlab.ui.theme.OrbitTokens

private val VerdeAlta = Color(0xFF7FC8A0)

/** Investimentos no app do banco: o que você tem, quanto rende e onde dá pra aplicar. */
@Composable
internal fun SecaoInvestimentos(mundoId: String, antigo: Boolean, esconder: Boolean) {
    val todos by Investimentos.dados.collectAsState()
    val d = todos[mundoId] ?: Investimentos.Dados()
    val moeda = MundoRepository.moeda(mundoId)
    val ativos = Investimentos.ativos(!antigo)
    var aplicando by remember { mutableStateOf<Investimentos.Ativo?>(null) }
    var resgatando by remember { mutableStateOf<Investimentos.Ativo?>(null) }
    var erro by remember { mutableStateOf<String?>(null) }
    fun valor(c: Long) = if (esconder) "$moeda ••••" else MundoRepository.emReais(c, moeda)
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (antigo) "Negócios e posses que rendem" else "Investimentos", color = OrbitTokens.textHiN, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        if (d.posicoes.isNotEmpty()) {
            val ganho = d.total - d.custoTotal
            Text(
                "Total ${valor(d.total)} · " + (if (ganho >= 0) "+" else "") + valor(ganho),
                color = if (ganho >= 0) VerdeAlta else VermelhoSuave,
                fontSize = 13.sp,
            )
        } else {
            Text(
                if (antigo) "Nada aplicado ainda. Dinheiro parado não cresce." else "Nada aplicado ainda. O app calcula o rendimento a cada dia da história.",
                color = OrbitTokens.textLowN,
                fontSize = 12.5.sp,
            )
        }
        erro?.let { Text(it, color = VermelhoSuave, fontSize = 12.5.sp) }
        ativos.forEach { a ->
            val pos = d.posicoes.firstOrNull { it.ativo == a.id }
            val varDia = Investimentos.variacaoDia(d, a.id)
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(OrbitTokens.graphiteSurf)
                    .border(1.dp, OrbitTokens.graphiteHair, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(a.nome, color = OrbitTokens.textHiN, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text("${a.tipo} · ~${(a.retorno * 100).toInt()}% ao ano" + if (a.aluguel > 0) " + renda mensal" else "", color = OrbitTokens.textLowN, fontSize = 11.5.sp)
                    }
                    if (varDia != null && a.risco > 0.01) {
                        val pct = varDia * 100
                        Text((if (pct >= 0) "+" else "") + "%.1f%%".format(pct) + " hoje", color = if (pct >= 0) VerdeAlta else VermelhoSuave, fontSize = 12.sp)
                    }
                }
                Text(a.descricao, color = OrbitTokens.textMidN, fontSize = 12.sp, lineHeight = 16.sp)
                if (pos != null) {
                    val v = d.valor(pos)
                    val g = v - pos.custo
                    Text(
                        "Você tem ${valor(v)} (" + (if (g >= 0) "+" else "") + valor(g) + ")",
                        color = OrbitTokens.textHiN,
                        fontSize = 13.sp,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(if (antigo) "Investir" else "Aplicar") { erro = null; aplicando = a }
                    if (pos != null) Chip("Resgatar") { erro = null; resgatando = a }
                    Spacer(Modifier.width(1.dp))
                    Text("mín. ${MundoRepository.emReais(a.minimo, moeda)}", color = OrbitTokens.textLowN, fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterVertically))
                }
            }
        }
        Text(
            "Valores de referência pra um jogo justo, não recomendação de investimento.",
            color = OrbitTokens.textLowN,
            fontSize = 11.sp,
        )
    }
    aplicando?.let { a ->
        DialogoEditarTexto(
            titulo = (if (antigo) "Investir em " else "Aplicar em ") + a.nome,
            inicial = "",
            dica = "Quanto? Ex.: 500",
            linhas = 1,
            onSalvar = { erro = MundoRepository.aplicarInvestimento(mundoId, a, it) },
            onFechar = { aplicando = null },
        )
    }
    resgatando?.let { a ->
        DialogoEditarTexto(
            titulo = "Resgatar de " + a.nome,
            inicial = "",
            dica = "Quanto? Vazio = tudo",
            linhas = 1,
            onSalvar = { erro = MundoRepository.resgatarInvestimento(mundoId, a, it) },
            onFechar = { resgatando = null },
        )
    }
}
