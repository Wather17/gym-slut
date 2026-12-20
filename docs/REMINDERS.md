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

## Domínios registrados

| `domainKey` / `id` | Checker (`@Binds @IntoSet`) | Rota de destino | Padrão opt-in | Elegibilidade |
| --- | --- | --- | --- | --- |
| `body_weight` | `BodyWeightReminderEligibilityChecker` | `body_weight/WEIGHT` | Desligado (`07:30`, a cada 2 dias) | Elegível se não suprimido por pesagem registrada no dia civil local. |
| `waist_measurement` | `WaistReminderEligibilityChecker` | `body_weight/WAIST` | Desligado (`07:30`, semanal) | Elegível se não suprimido por medida de cintura registrada no dia civil local. |
| `academy_review` | `AcademyReminderEligibilityChecker` | `academy` (`AppDestination.Academy.route`) | Desligado (`20:00`, `DAILY`, snooze ativo) | Elegível apenas quando o lembrete estiver habilitado e houver ao menos 1 cartão devido (`dueEpochMs <= nowEpochMs`) ou cartão novo ativo disponível dentro do `dailyNewLimit` diário. |

A negação de `POST_NOTIFICATIONS` nunca bloqueia o acesso nem o estudo na Gym Academy; o lembrete permanece desligado e pode ser reativado a qualquer momento em **Configurações da Academy**.

## Persistência e manutenção

Room 14→15 cria a tabela `reminders` sem tocar nos dados existentes (e Room 15→16 adiciona a coluna `suppressIfSatisfiedToday`). Backup schema 13+ exporta/restaura a lista `reminders` (incluindo `academy_review`) e reagenda lembretes habilitados ao concluir a restauração; backups antigos continuam válidos e recebem lista vazia. Após implementar novas rotas ou domínios de lembrete, registrar o checker por multibinding Hilt e cobrir a elegibilidade quando a notificação é disparada por alarme ou snooze.
