package by.bsuir.warehouse.server;

/** Factory Method: subclasses decide which posting strategy to create. */
abstract class StrategyFactory {
    final PostingStrategies forType(String type) {return create(type);}
    protected abstract PostingStrategies create(String type);

    static final class Default extends StrategyFactory {
        @Override protected PostingStrategies create(String type) {
            return switch(type) {
                case "RECEIPT" -> new PostingStrategies.Receipt();
                case "ISSUE" -> new PostingStrategies.Issue();
                case "TRANSFER" -> new PostingStrategies.Transfer();
                case "RESERVE" -> new PostingStrategies.Reserve();
                case "RELEASE" -> new PostingStrategies.Release();
                default -> throw new IllegalArgumentException("Неверный тип документа");
            };
        }
    }
}
