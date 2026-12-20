package by.bsuir.warehouse.server;

import java.sql.Connection;
import java.sql.SQLException;

/** Domain hierarchy plus Strategy and Factory Method for document posting. */
abstract class PostingStrategies {
    abstract void post(Connection c,long doc,long from,long to,long product,int qty) throws SQLException;

    static final class Receipt extends PostingStrategies {
        @Override void post(Connection c,long doc,long from,long to,long product,int qty) throws SQLException {
            WarehouseService.change(c,from,product,qty,0);
            WarehouseService.movement(c,doc,from,product,qty);
        }
    }
    static final class Issue extends PostingStrategies {
        @Override void post(Connection c,long doc,long from,long to,long product,int qty) throws SQLException {
            WarehouseService.change(c,from,product,-qty,0);
            WarehouseService.movement(c,doc,from,product,-qty);
        }
    }
    static final class Transfer extends PostingStrategies {
        @Override void post(Connection c,long doc,long from,long to,long product,int qty) throws SQLException {
            WarehouseService.change(c,from,product,-qty,0);
            WarehouseService.change(c,to,product,qty,0);
            WarehouseService.movement(c,doc,from,product,-qty);
            WarehouseService.movement(c,doc,to,product,qty);
        }
    }
    static final class Reserve extends PostingStrategies {
        @Override void post(Connection c,long doc,long from,long to,long product,int qty) throws SQLException {
            WarehouseService.change(c,from,product,0,qty);
        }
    }
    static final class Release extends PostingStrategies {
        @Override void post(Connection c,long doc,long from,long to,long product,int qty) throws SQLException {
            WarehouseService.change(c,from,product,0,-qty);
        }
    }
}
