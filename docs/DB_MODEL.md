# Информационная модель

Схема в `sql/schema.sql` содержит 10 таблиц. Справочники `roles`, `suppliers`, `warehouses`, `products` не дублируют данные пользователей и движений. Составные ключи `inventory(warehouse_id, product_id)` и `document_lines(document_id, line_no)` отражают зависимости от обеих частей ключа. Все внешние ключи объявлены явно. Количество товара и резерва ограничено `CHECK`.

```mermaid
erDiagram
  roles ||--o{ users : grants
  suppliers o|--o{ products : provides
  warehouses ||--o{ inventory : contains
  products ||--o{ inventory : stocked
  users ||--o{ documents : creates
  warehouses ||--o{ documents : source
  documents ||--o{ document_lines : contains
  products ||--o{ document_lines : item
  documents ||--o{ movements : causes
  warehouses ||--o{ movements : records
  users ||--o{ audit_events : acts
```

`inventory` хранит текущую агрегированную величину, а `movements` — журнал проведённых изменений. Отмена разрешена только для черновика, поэтому проведённые движения не исчезают. Для корректировки проведённого документа нужен отдельный сторнирующий сценарий, который пока не реализован.

## Типы связей и мощности

| Родитель → потомок | Мощность | Тип связи | Основание |
|---|---|---|---|
| `warehouses` → `inventory` | 1:N | Идентифицирующая | `warehouse_id` входит в составной PK остатка. |
| `products` → `inventory` | 1:N | Идентифицирующая | `product_id` входит в составной PK остатка. |
| `documents` → `document_lines` | 1:N | Идентифицирующая | `document_id` входит в составной PK строки. |
| `roles` → `users` | 1:N | Неидентифицирующая | `role_id` не входит в PK пользователя. |
| `suppliers` → `products` | 1:N, связь необязательна у товара | Неидентифицирующая | `supplier_id` — nullable FK, не часть PK. |
| `documents` → `movements` | 1:N | Неидентифицирующая | У движения собственный PK `id`. |

В остальных дочерних таблицах внешние ключи также не входят в самостоятельный PK и являются неидентифицирующими, если в таблице SQL не указано обратное.
