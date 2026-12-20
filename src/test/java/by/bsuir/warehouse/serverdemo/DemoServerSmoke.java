package by.bsuir.warehouse.serverdemo;

import by.bsuir.warehouse.common.Wire;

public final class DemoServerSmoke {
    public static void main(String[] args) throws Exception {
        DemoReadService service=new DemoReadService();
        String token=service.dispatch(Wire.map("action","login","login","demo","password",System.getenv("WAREHOUSE_DEMO_PASSWORD"))).get("token");
        try {
            service.dispatch(Wire.map("action","createDocument","token",token));
            throw new AssertionError("DEMO-сервер принял запись");
        } catch(IllegalArgumentException expected) {
            if(!expected.getMessage().contains("только просмотр"))throw expected;
        }
        System.out.println("OK: demo server rejects document writes");
    }
}
