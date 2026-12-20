# UML-модель основных классов

```mermaid
classDiagram
  class WarehouseWindow {
    -Api api
    -JTabbedPane tabs
    +WarehouseWindow()
    -createDocument()
    -startTutorial()
  }
  class Api {
    -String host
    -int port
    -String token
    +call(action, fields)
  }
  class ServerMain {
    +main(args)
    -handle(socket, service)
  }
  class WarehouseService {
    -Database db
    -StrategyFactory strategyFactory
    +dispatch(request)
    +ensureAdmin()
  }
  class Database {
    -String url
    +open() Connection
  }
  class StrategyFactory {
    <<abstract>>
    +forType(type) PostingStrategies
    #create(type) PostingStrategies
  }
  class DefaultStrategyFactory {
    #create(type) PostingStrategies
  }
  class PostingStrategies {
    <<abstract>>
    +post(connection, document, from, to, product, quantity)
  }
  class Receipt
  class Issue
  class Transfer
  class Reserve
  class Release
  WarehouseWindow --> Api
  Api --> ServerMain : TCP
  ServerMain --> WarehouseService
  WarehouseService --> Database
  WarehouseService --> StrategyFactory
  StrategyFactory <|-- DefaultStrategyFactory
  StrategyFactory --> PostingStrategies : creates
  PostingStrategies <|-- Receipt
  PostingStrategies <|-- Issue
  PostingStrategies <|-- Transfer
  PostingStrategies <|-- Reserve
  PostingStrategies <|-- Release
```

Диаграмма отражает текущие классы, но ещё должна быть оформлена как требуемый плакат A4 с обозначениями по правилам курсового проекта.
