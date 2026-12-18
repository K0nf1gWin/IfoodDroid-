# IfoodDroid

App Android pessoal para quem faz entregas de scooter elétrica (feito para a M10 Brabinha 1000W): mede o turno pelo GPS, registra cada corrida e mostra lucro, custos, metas e os melhores horários.

> Projeto pessoal, sem ligação com o iFood. Não lê a conta nem o app do iFood: você toca em "+ Corrida" e digita o valor que o iFood mostrou.

## Telas

- **Visual:** tema escuro "rua à noite" (asfalto e luz de poste), números em fonte condensada e um medidor em arco que enche até a meta.
- **Plano de janeiro:** sexta 20h–22h30, sábado 11h–14h e 20h–22h30, domingo 20h–22h30 (10h30 por semana). A tela inicial mostra o próximo turno.
- **Simulador:** horas por semana, rotas por hora, valor médio, gorjeta, km por rota e chuva; mostra lucro da semana e do mês, horas para bater a meta, custos da M10 e se a bateria aguenta o dia mais longo.

- **Online:** botão "Ficar online" liga o GPS (com notificação fixa), conta o tempo e os km. A cada entrega, "+ Corrida" com o valor e a gorjeta; o app guarda a hora, os km desde a corrida anterior e o lugar. Mostra ganho, custo da M10, lucro, R$/hora e a meta do dia ao vivo. "Ficar offline" salva o turno.
- **Resumo:** lucro do mês, quanto falta para a meta e quantas horas faltam no seu ritmo, de onde vem e para onde vai o dinheiro (ganhos, energia, desgaste, custos fixos), metas do dia, da semana e do mês.
- **Análise:** preço médio das corridas (média, mediana, por km, curtas/médias/longas), melhores horários por dia da semana e hora, gráfico por hora do dia, por dia da semana, por turno, e as regiões onde mais saiu corrida (abre no mapa).
- **Turnos:** histórico com lucro e R$/hora de cada turno; dá para lançar ou corrigir turnos à mão.
- **Ajustes:** meta de lucro do mês, dias por semana, e os custos da scooter: bateria (60V × 20Ah = 1,2 kWh), autonomia real, tarifa da luz, desgaste por km e custos fixos.

Tudo fica salvo só no celular. O botão de compartilhar exporta turnos e corridas em CSV.

## Como instalar

1. Abra a aba **Releases** deste repositório no celular.
2. Baixe o `IfoodDroid.apk` da versão mais recente.
3. Abra o arquivo e permita "instalar apps desconhecidos" quando o Android pedir.
4. Na primeira vez que ficar online, permita a localização **"Durante o uso do app"** e as notificações.

Cada push na branch `main` gera um APK novo pelo GitHub Actions.

## Tecnologia

Kotlin + Jetpack Compose (Material 3), GPS pelo `LocationManager` do Android (sem Google Play Services), minSdk 26 (Android 8).
