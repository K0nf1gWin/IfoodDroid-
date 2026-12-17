# IfoodDroid

App Android pessoal para controlar os ganhos das entregas: registra cada turno e mostra quanto falta para a meta do mês.

> Projeto pessoal, sem ligação com o iFood. Não acessa a conta nem o app do iFood: você anota os valores à mão depois de cada turno.

## O que faz

- **Novo turno:** data, turno (Almoço / Tarde / Noite), horas, entregas, ganhos do iFood, gorjetas, km e observações.
- **Resumo do mês:** total ganho, % da meta, quanto falta, quanto sobra livre depois da reserva de desgaste, R$/hora, R$/entrega, horas e km.
- **Qual turno rende mais:** R$/hora de cada turno, com estrela no melhor.
- **Ajustes:** meta livre (padrão R$ 1.300) e reserva de desgaste (padrão R$ 100).
- **Exportar:** botão de compartilhar gera um CSV (separado por `;`) para abrir na planilha.
- Tudo fica salvo só no celular.

## Como instalar

1. Abra a aba **Releases** deste repositório no celular.
2. Baixe o `IfoodDroid.apk` da versão mais recente.
3. Abra o arquivo e permita "instalar apps desconhecidos" quando o Android pedir.

Cada push na branch `main` gera um APK novo pelo GitHub Actions.

## Tecnologia

Kotlin + Jetpack Compose (Material 3), minSdk 26 (Android 8).
