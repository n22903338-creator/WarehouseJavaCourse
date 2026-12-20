package by.bsuir.warehouse.integration;

import by.bsuir.warehouse.client.Api;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public final class IntegrationTest {
    public static void main(String[] args) throws Exception {
        Api admin=new Api("127.0.0.1",7654);
        admin.call("login","login","admin","password",System.getenv("WAREHOUSE_ADMIN_PASSWORD"));
        int before=quantity(admin.call("stock").get("table"),"SKU-102");
        String receipt=admin.call("createDocument","type","RECEIPT","warehouse","1","product","2",
            "qty","3","partner","Интеграционный тест").get("id");
        admin.call("approveDocument","id",receipt);
        int afterReceipt=quantity(admin.call("stock").get("table"),"SKU-102");
        if(afterReceipt!=before+3)throw new AssertionError("Приход не изменил остаток");

        String issue=admin.call("createDocument","type","ISSUE","warehouse","1","product","2",
            "qty","2","partner","Интеграционный тест").get("id");
        admin.call("approveDocument","id",issue);
        int afterIssue=quantity(admin.call("stock").get("table"),"SKU-102");
        if(afterIssue!=before+1)throw new AssertionError("Расход не изменил остаток");

        String tooLarge=admin.call("createDocument","type","ISSUE","warehouse","1","product","2",
            "qty","1000000","partner","Интеграционный тест").get("id");
        try {admin.call("approveDocument","id",tooLarge);throw new AssertionError("Сверхрасход проведён");}
        catch(IOException expected) { }
        if(quantity(admin.call("stock").get("table"),"SKU-102")!=afterIssue)
            throw new AssertionError("Неуспешная транзакция изменила остаток");
        admin.call("cancelDocument","id",tooLarge);

        String suffix=Long.toString(System.currentTimeMillis());
        String clerk="clerk"+suffix,manager="manager"+suffix;
        admin.call("createUser","login",clerk,"role","CLERK","password","ClerkPassword!123");
        admin.call("createUser","login",manager,"role","MANAGER","password","ManagerPassword!123");
        Api clerkApi=new Api("127.0.0.1",7654);
        clerkApi.call("login","login",clerk,"password","ClerkPassword!123");
        String draft=clerkApi.call("createDocument","type","RECEIPT","warehouse","1","product","2",
            "qty","1","partner","Проверка ролей").get("id");
        try {clerkApi.call("approveDocument","id",draft);throw new AssertionError("Кладовщик провёл документ");}
        catch(IOException expected) { }
        Api managerApi=new Api("127.0.0.1",7654);
        managerApi.call("login","login",manager,"password","ManagerPassword!123");
        managerApi.call("approveDocument","id",draft);
        if(quantity(admin.call("stock").get("table"),"SKU-102")!=afterIssue+1)
            throw new AssertionError("Руководитель не провёл документ");

        int sourceBefore=quantity(admin.call("stock").get("table"),"SKU-103",1);
        int targetBefore=quantity(admin.call("stock").get("table"),"SKU-103",2);
        String transfer=admin.call("createDocument","type","TRANSFER","warehouse","1","target","2",
            "product","3","qty","1","partner","Межскладское перемещение").get("id");
        admin.call("approveDocument","id",transfer);
        if(quantity(admin.call("stock").get("table"),"SKU-103",1)!=sourceBefore-1
            || quantity(admin.call("stock").get("table"),"SKU-103",2)!=targetBefore+1)
            throw new AssertionError("Перемещение не сбалансировано");

        String reserve=admin.call("createDocument","type","RESERVE","warehouse","1","product","3",
            "qty","1","partner","Резерв теста").get("id");
        admin.call("approveDocument","id",reserve);
        String release=admin.call("createDocument","type","RELEASE","warehouse","1","product","3",
            "qty","1","partner","Снятие резерва теста").get("id");
        admin.call("approveDocument","id",release);
        for(String action:new String[]{"lowStock","analytics","reorderPlan","movements","documents","audit"})
            if(!admin.call(action).containsKey("table"))throw new AssertionError(action);

        int available=quantity(admin.call("stock").get("table"),"SKU-101");
        if(available==0) {
            String refill=admin.call("createDocument","type","RECEIPT","warehouse","1","product","1",
                "qty","5","partner","Параллельный тест").get("id");
            admin.call("approveDocument","id",refill);available=5;
        }
        String first=admin.call("createDocument","type","ISSUE","warehouse","1","product","1",
            "qty",Integer.toString(available),"partner","Параллельный тест 1").get("id");
        String second=admin.call("createDocument","type","ISSUE","warehouse","1","product","1",
            "qty",Integer.toString(available),"partner","Параллельный тест 2").get("id");
        ExecutorService pool=Executors.newFixedThreadPool(2);CountDownLatch start=new CountDownLatch(1);
        Future<Boolean> a=pool.submit(()->{start.await();return approve(admin,first);});
        Future<Boolean> b=pool.submit(()->{start.await();return approve(admin,second);});
        start.countDown();int successes=(a.get()?1:0)+(b.get()?1:0);pool.shutdown();
        if(successes!=1 || quantity(admin.call("stock").get("table"),"SKU-101")!=0)
            throw new AssertionError("Параллельный расход нарушил остаток");
        System.out.println("OK: MySQL, roles, documents, stock, rollback, transfer, reserve, analytics, concurrency");
    }

    private static boolean approve(Api api,String id) throws Exception {
        try {api.call("approveDocument","id",id);return true;}
        catch(IOException expected) {return false;}
    }

    private static int quantity(String table,String sku) {
        return quantity(table,sku,1);
    }
    private static int quantity(String table,String sku,int warehouse) {
        String[] rows=table.split("\n");
        String[] headers=rows[0].split("\t");
        int skuColumn=-1,qtyColumn=-1;
        for(int i=0;i<headers.length;i++) {if(headers[i].equals("sku"))skuColumn=i;if(headers[i].equals("qty"))qtyColumn=i;}
        for(int i=1;i<rows.length;i++) {
            String[] cells=rows[i].split("\t");
            if(cells[skuColumn].equals(sku) && cells[0].equals(Integer.toString(warehouse)))return Integer.parseInt(cells[qtyColumn]);
        }
        throw new AssertionError("Товар не найден: "+sku);
    }
}
