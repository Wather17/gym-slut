# Lembretes locais

Os lembretes são armazenados na tabela `reminders` e usam uma recorrência baseada na data-âncora e no horário civil local. O agendador mantém essa fase ao recalcular alarmes após reinício, mudança de fuso ou atualização do aplicativo; ele não solicita permissão de alarme exato.

## Contrato

- `ONCE`: uma data e hora locais.
- `DAILY`: todos os dias a partir de `anchorDate`.
- `WEEKLY_DAYS`: dias ISO (`1` = segunda, `7` = domingo).
- `EVERY_N_DAYS`: repete de `anchorDate` em intervalos de pelo menos um dia.
- O snooze é um disparo separado e não altera a recorrência regular.
- O domínio fornece `ReminderEligibilityChecker` para validar se a notificação ainda é pertinente antes da entrega.

O destino é uma rota existente de navegação do app. Notificações usam o canal `Lembretes`, separado do timer de descanso.

## Persistência e manutenção

Room 14→15 cria a tabela sem tocar nos dados existentes. Backup schema 13 exporta/restaura a lista `reminders`; backups antigos continuam válidos e recebem lista vazia. Após implementar novas rotas ou domínios de lembrete, registrar o checker por multibinding Hilt e cobrir a elegibilidade quando a notificação é disparada por alarme ou snooze.
