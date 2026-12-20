package by.bsuir.warehouse.client;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.IOException;
import java.util.Map;
import java.util.HashMap;
import java.util.Locale;
import java.util.function.Consumer;

/** Swing client: presentation only; all rules and SQL are on the server. */
public final class WarehouseWindow extends JFrame {
    private Api api;
    private String role="";
    private boolean tutorialCancelled=false;
    private final boolean demo=Boolean.getBoolean("warehouse.demo");
    private final JTabbedPane tabs=new JTabbedPane();
    private final JTable stock=new JTable(), low=new JTable(), analytics=new JTable(), documents=new JTable(),
        movements=new JTable(), reorder=new JTable(), suppliers=new JTable(), products=new JTable(), audit=new JTable();
    private final JButton login=new JButton("Войти"), create=new JButton("Создать документ"),
        approve=new JButton("Провести"), cancel=new JButton("Отменить черновик"),
        addUser=new JButton("Добавить пользователя"), addProduct=new JButton("Добавить товар"), hideProduct=new JButton("Удалить товар"), restoreProduct=new JButton("Восстановить товар"), tutorial=new JButton("Обучение");
    private final JTextField host=new JTextField("localhost",12),port=new JTextField("7654",5),user=new JTextField("admin",10);
    private final JPasswordField password=new JPasswordField(12);
    private final JLabel status=new JLabel("Нет соединения");

    public WarehouseWindow() {
        super("Складские запасы — Java / MySQL" + (Boolean.getBoolean("warehouse.demo") ? " — DEMO" : ""));
        ClientSettings settings=ClientSettings.load();host.setText(settings.host());port.setText(Integer.toString(settings.port()));
        setDefaultCloseOperation(EXIT_ON_CLOSE);setSize(1100,720);setLocationRelativeTo(null);
        setLayout(new BorderLayout(8,8));
        JPanel top=new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(new JLabel("Сервер"));top.add(host);top.add(new JLabel("Порт"));top.add(port);
        top.add(new JLabel("Логин"));top.add(user);top.add(new JLabel("Пароль"));top.add(password);
        top.add(login);top.add(tutorial);add(top,BorderLayout.NORTH);
        login.addActionListener(e -> login());tutorial.addActionListener(e -> startTutorial());
        tabs.addTab("Главная",home());
        tabs.addTab("Остатки",tablePage(stock,"stock"));
        tabs.addTab("Дефицит",tablePage(low,"lowStock"));
        tabs.addTab("Аналитика",tablePage(analytics,"analytics"));
        tabs.addTab("План закупок",tablePage(reorder,"reorderPlan"));
        tabs.addTab("Документы",documentsPage());
        tabs.addTab("Движения",tablePage(movements,"movements"));
        tabs.addTab("Поставщики",tablePage(suppliers,"suppliers"));
        tabs.addTab("Товары",productsPage());
        tabs.addTab("Аудит",tablePage(audit,"audit"));
        add(tabs,BorderLayout.CENTER);add(status,BorderLayout.SOUTH);
        if(demo) {user.setText("demo");tabs.setEnabledAt(9,false);status.setText("DEMO · только просмотр · 7 дней / 20 запусков");}
        create.addActionListener(e -> createDocument());
        approve.addActionListener(e -> documentAction("approveDocument"));
        cancel.addActionListener(e -> documentAction("cancelDocument"));
        addUser.addActionListener(e -> createUser());
        addProduct.addActionListener(e -> createProduct());
        hideProduct.addActionListener(e -> deactivateProduct());
        restoreProduct.addActionListener(e -> restoreProduct());
        setControlsEnabled(false);
        enableByRole();
    }

    private JPanel home() {
        JPanel panel=new JPanel(new BorderLayout());
        JLabel label=new JLabel("<html><h1>Управление складскими запасами</h1><p>Войдите, затем откройте разделы сверху.</p><p>Все операции обрабатывает Java-сервер; данные хранятся в MySQL.</p></html>");
        label.setBorder(BorderFactory.createEmptyBorder(25,30,10,10));panel.add(label,BorderLayout.NORTH);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton stockButton=new JButton("Показать остатки");stockButton.addActionListener(e->{tabs.setSelectedIndex(1);refresh(stock,"stock");});
        actions.add(stockButton);actions.add(create);actions.add(addUser);panel.add(actions,BorderLayout.CENTER);
        return panel;
    }

    private JPanel tablePage(JTable table,String action) {
        JPanel panel=new JPanel(new BorderLayout());panel.add(new JScrollPane(table),BorderLayout.CENTER);
        JButton refresh=new JButton("Обновить");refresh.addActionListener(e->refresh(table,action));
        JPanel bar=new JPanel(new FlowLayout(FlowLayout.LEFT));bar.add(refresh);
        String title=tableTitle(action);
        JButton excel=new JButton("Экспорт Excel"),word=new JButton("Экспорт Word"),pdf=new JButton("Экспорт PDF");
        excel.addActionListener(e->ExportUtil.export(table,title+" — Excel",this));
        word.addActionListener(e->ExportUtil.export(table,title+" — Word",this));
        pdf.addActionListener(e->ExportUtil.export(table,title+" — PDF",this));
        bar.add(excel);bar.add(word);bar.add(pdf);panel.add(bar,BorderLayout.NORTH);
        return panel;
    }

    private static String tableTitle(String action) {
        switch(action){case "stock":return "Остатки";case "lowStock":return "Дефицит";case "analytics":return "Аналитика запасов";
            case "reorderPlan":return "План закупок";case "documents":return "Электронные документы";case "movements":return "Движения товаров";
            case "suppliers":return "Поставщики";case "audit":return "Журнал аудита";default:return "Отчёт";}
    }

    private JPanel documentsPage() {
        JPanel panel=tablePage(documents,"documents");
        JPanel bar=new JPanel(new FlowLayout(FlowLayout.LEFT));
        bar.add(approve);bar.add(cancel);
        JButton lines=new JButton("Подробнее о документе");lines.addActionListener(e -> showDocumentDetails());
        JButton ex=new JButton("Экспорт выбранного документа"); ex.addActionListener(e->exportSelectedDocument("Excel"));
        JButton wd=new JButton("Word выбранного"); wd.addActionListener(e->exportSelectedDocument("Word"));
        JButton pd=new JButton("PDF выбранного"); pd.addActionListener(e->exportSelectedDocument("PDF"));
        documents.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent e) { if(e.getClickCount()==2) showDocumentDetails(); }
        });
        bar.add(lines);bar.add(ex);bar.add(wd);bar.add(pd);panel.add(bar,BorderLayout.SOUTH);return panel;
    }

    private void exportSelectedDocument(String format) {
        int row=documents.getSelectedRow(); if(row<0){info("Сначала выберите документ в таблице");return;}
        javax.swing.table.TableModel source=documents.getModel();
        String id=String.valueOf(source.getValueAt(row,0));
        call("documentLines", r -> {
            String[] columns={"Раздел","Поле","Значение","Артикул","Товар","Количество","Единица измерения"};
            java.util.List<Object[]> out=new java.util.ArrayList<>();
            for(int c=0;c<source.getColumnCount();c++) out.add(new Object[]{"Реквизиты",headerName(source.getColumnName(c)),source.getValueAt(row,c),"","","",""});
            String raw=r.getOrDefault("table",""); String[] lines=raw.split("\\n",-1);
            if(lines.length>0){String[] h=lines[0].split("\\t",-1);for(int i=1;i<lines.length;i++){if(lines[i].trim().isEmpty())continue;String[] v=lines[i].split("\\t",-1);out.add(new Object[]{"Состав товара","Строка "+i,"",v.length>1?v[1]:"",v.length>2?v[2]:"",v.length>3?v[3]:"",v.length>4?v[4]:""});}}
            Object[][] data=out.toArray(new Object[0][]); JTable detail=new JTable(new DefaultTableModel(data,columns));
            ExportUtil.export(detail,"Документ №"+id+" — "+format,this);
        },"id",id);
    }

    private JPanel productsPage() {
        JPanel panel=tablePage(products,"products");
        JPanel bar=new JPanel(new FlowLayout(FlowLayout.LEFT)); bar.add(addProduct); bar.add(hideProduct);bar.add(restoreProduct);
        panel.add(bar,BorderLayout.SOUTH); return panel;
    }

    private void login() {
        try {int portNumber=Integer.parseInt(port.getText().trim());api=new Api(host.getText().trim(),portNumber);
             new ClientSettings(host.getText().trim(),portNumber).save();}
        catch(Exception e) {error(e);return;}
        String loginName=user.getText().trim(),secret=new String(password.getPassword());
        call("login",r->{role=r.get("role");setControlsEnabled(true);status.setText((demo?"DEMO · только просмотр · ":"")+"Пользователь: "+loginName+" · роль: "+role);enableByRole();
            info("Вход выполнен успешно. Добро пожаловать, "+loginName+"!");
            refresh(stock,"stock"); refresh(low,"lowStock"); refresh(analytics,"analytics"); refresh(reorder,"reorderPlan");
            refresh(documents,"documents"); refresh(movements,"movements"); refresh(suppliers,"suppliers"); refresh(products,"products"); if(!demo) refresh(audit,"audit");},
            "login",loginName,"password",secret);
        password.setText("");
    }

    private void createDocument() {
        if(demo) {info("Доступно в полной версии.");return;}
        JTextField type=new JTextField("RECEIPT"),warehouse=new JTextField("1"),target=new JTextField("2"),
            product=new JTextField("1"),qty=new JTextField("1"),partner=new JTextField("Внутренний склад");
        JPanel form=new JPanel(new GridLayout(0,2,6,6));
        for(Component[] pair:new Component[][] {
            {new JLabel("Тип: RECEIPT / ISSUE / TRANSFER / RESERVE / RELEASE"),type},
            {new JLabel("ID склада"),warehouse},{new JLabel("ID целевого склада (для TRANSFER)"),target},
            {new JLabel("ID товара"),product},{new JLabel("Количество"),qty},{new JLabel("Контрагент"),partner}
        }) {form.add(pair[0]);form.add(pair[1]);}
        if(JOptionPane.showConfirmDialog(this,form,"Новый документ",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        call("createDocument",r->{info("Создан черновик №"+r.get("id"));tabs.setSelectedIndex(5);refresh(documents,"documents");},
            "type",type.getText().trim().toUpperCase(),"warehouse",warehouse.getText().trim(),
            "target",target.getText().trim(),"product",product.getText().trim(),
            "qty",qty.getText().trim(),"partner",partner.getText().trim());
    }

    private void documentAction(String action) {
        if(demo) {info("Доступно в полной версии.");return;}
        String id=selectedId(documents);if(id==null)return;
        call(action,r->{info(r.get("message"));refresh(documents,"documents");refresh(stock,"stock");},"id",id);
    }

    private void createUser() {
        if(demo) {info("Доступно в полной версии.");return;}
        JTextField name=new JTextField(),roleField=new JTextField("CLERK");JPasswordField pass=new JPasswordField();
        JPanel form=new JPanel(new GridLayout(0,2));form.add(new JLabel("Логин"));form.add(name);
        form.add(new JLabel("Роль: ADMIN / CLERK / MANAGER"));form.add(roleField);
        form.add(new JLabel("Пароль от 12 символов"));form.add(pass);
        if(JOptionPane.showConfirmDialog(this,form,"Новый пользователь",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        call("createUser",r->info(r.get("message")),"login",name.getText().trim(),
            "role",roleField.getText().trim().toUpperCase(),"password",new String(pass.getPassword()));
    }

    private void createProduct() {
        if(demo) {info("Доступно в полной версии.");return;}
        JTextField sku=new JTextField(), name=new JTextField(), unit=new JTextField("шт"), minimum=new JTextField("0"), supplier=new JTextField("1");
        JPanel form=new JPanel(new GridLayout(0,2,6,6));
        form.add(new JLabel("Артикул"));form.add(sku);form.add(new JLabel("Название"));form.add(name);
        form.add(new JLabel("Единица измерения"));form.add(unit);form.add(new JLabel("Минимальный остаток"));form.add(minimum);
        form.add(new JLabel("Код поставщика"));form.add(supplier);
        if(JOptionPane.showConfirmDialog(this,form,"Добавить товар",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        call("createProduct",r->{info(r.get("message"));refresh(products,"products");},"sku",sku.getText().trim(),"name",name.getText().trim(),"unit",unit.getText().trim(),"minimum",minimum.getText().trim(),"supplier",supplier.getText().trim());
    }

    private void deactivateProduct() {
        if(demo) {info("Доступно в полной версии.");return;}
        String id=selectedId(products); if(id==null)return;
        call("deactivateProduct",r->{info(r.get("message"));refresh(products,"products");},"id",id);
    }
    private void restoreProduct() {if(demo){info("Доступно в полной версии.");return;}String id=selectedId(products);if(id==null)return;call("restoreProduct",r->{info(r.get("message"));refresh(products,"products");},"id",id);}

    private void refresh(JTable table,String action) {
        if(api==null)return;
        call(action,r->setTable(table,r.getOrDefault("table","")));
    }

    private void call(String action,Consumer<Map<String,String>> success,String... fields) {
        if(api==null) {info("Сначала войдите в систему");return;}
        new SwingWorker<Map<String,String>,Void>() {
            protected Map<String,String> doInBackground() throws Exception {return api.call(action,fields);}
            protected void done() {try {success.accept(get());}catch(Exception e) {error(e.getCause()==null?e:e.getCause());}}
        }.execute();
    }

    private void setTable(JTable table,String text) {
        String[] rows=text.split("\n",-1);String[] headings=rows[0].split("\t",-1);
        String[] ruHeadings=new String[headings.length];
        for(int i=0;i<headings.length;i++)ruHeadings[i]=headerName(headings[i]);
        DefaultTableModel model=new DefaultTableModel(ruHeadings,0) {public boolean isCellEditable(int row,int col){return false;}};
        for(int i=1;i<rows.length;i++)if(!rows[i].trim().isEmpty()) {
            String[] values=rows[i].split("\t",-1);
            for(int c=0;c<values.length&&c<headings.length;c++)values[c]=cellValue(headings[c],values[c]);
            model.addRow(values);
        }
        table.setModel(model); javax.swing.table.TableRowSorter<DefaultTableModel> sorter=new javax.swing.table.TableRowSorter<>(model);
        for(int c=0;c<headings.length;c++) {String h=headings[c]; if(h.endsWith("id")||h.equals("id")||h.contains("qty")||h.equals("line_no")) sorter.setComparator(c,(a,b)->{try{return Long.compare(Long.parseLong(a.toString()),Long.parseLong(b.toString()));}catch(Exception e){return a.toString().compareToIgnoreCase(b.toString());}});}
        table.setRowSorter(sorter);
    }

    private void showDocumentDetails() {
        String id=selectedId(documents); if(id==null)return;
        call("documentLines",r -> {
            String raw=r.getOrDefault("table","");
            String[] rows=raw.split("\n",-1);
            if(rows.length==0){info("У документа нет строк");return;}
            String[] h=rows[0].split("\t",-1);
            StringBuilder out=new StringBuilder("Документ №").append(id).append("\n\nСостав документа:\n");
            for(int i=0;i<h.length;i++)out.append(headerName(h[i])).append(i+1<h.length?" | ":"\n");
            for(int i=1;i<rows.length;i++)if(!rows[i].trim().isEmpty()) {
                String[] v=rows[i].split("\t",-1);out.append('\n');
                for(int c=0;c<v.length;c++)out.append(cellValue(c<h.length?h[c]:"",v[c])).append(c+1<v.length?" | ":"");
            }
            JTextArea area=new JTextArea(out.toString());area.setEditable(false);area.setLineWrap(true);area.setWrapStyleWord(true);
            area.setBorder(BorderFactory.createEmptyBorder(10,10,10,10));
            JOptionPane.showMessageDialog(this,new JScrollPane(area),"Сведения о документе №"+id,JOptionPane.INFORMATION_MESSAGE);
        },"id",id);
    }

    private static String headerName(String h) {
        Map<String,String> m=new HashMap<>();
        m.put("id","Номер");m.put("doc_type","Тип документа");m.put("status","Статус");m.put("warehouse","Склад");
        m.put("target","Склад назначения");m.put("partner","Контрагент");m.put("creator","Создал");m.put("created_at","Дата создания");
        m.put("approved_by","Утвердил");m.put("approved_at","Дата утверждения");m.put("warehouse_id","Код склада");m.put("product_id","Код товара");
        m.put("approver","Утвердил");
        m.put("product","Товар");m.put("sku","Артикул");m.put("unit","Единица измерения");m.put("minimum_qty","Минимальный остаток");
        m.put("qty","Количество");m.put("reserved_qty","Зарезервировано");m.put("available","Доступно");m.put("delta_qty","Изменение количества");
        m.put("reserved_units","Зарезервировано всего");m.put("total_units","Всего единиц");m.put("product_count","Количество товаров");
        m.put("low_count","Позиций ниже минимума");m.put("supplier","Поставщик");m.put("buy_qty","Докупить");m.put("action_code","Действие");
        m.put("entity_id","Код объекта");m.put("line_no","№ строки");m.put("doc_id","Код документа");
        m.put("login","Логин");m.put("document_id","Номер документа");
        m.put("name","Название");m.put("email","Электронная почта");m.put("active","Активен");m.put("supplier_id","Код поставщика");
        return m.getOrDefault(h,h);
    }

    private static String cellValue(String header,String value) {
        if(value==null)return "";
        if("action_code".equals(header)) return value.replace("LOGIN","Вход").replace("CREATE_DOCUMENT","Создание документа")
                .replace("APPROVE_DOCUMENT","Проведение документа").replace("CANCEL_DOCUMENT","Отмена документа");
        switch(value) {
            case "RECEIPT": return "Приход"; case "ISSUE": return "Расход"; case "TRANSFER": return "Перемещение";
            case "RESERVE": return "Резерв"; case "RELEASE": return "Снятие резерва";
            case "DRAFT": return "Черновик"; case "APPROVED": return "Проведён"; case "CANCELLED": return "Отменён";
            case "ADMIN": return "Администратор"; case "CLERK": return "Кладовщик"; case "MANAGER": return "Руководитель";
            default: return value;
        }
    }

    private String selectedId(JTable table) {
        int row=table.getSelectedRow();if(row<0){info("Выберите документ в таблице");return null;}
        return table.getValueAt(row,0).toString();
    }

    private void enableByRole() {
        create.setEnabled(!demo && (role.equals("ADMIN")||role.equals("CLERK")));
        approve.setEnabled(!demo && (role.equals("ADMIN")||role.equals("MANAGER")));
        cancel.setEnabled(!demo && (role.equals("ADMIN")||role.equals("MANAGER")));
        addUser.setEnabled(!demo && role.equals("ADMIN"));
        addProduct.setEnabled(!demo && role.equals("ADMIN")); hideProduct.setEnabled(!demo && role.equals("ADMIN"));
        restoreProduct.setEnabled(!demo && role.equals("ADMIN"));
    }
    private void setControlsEnabled(boolean enabled) { enableButtons(getContentPane(),enabled); }
    private void enableButtons(Container c,boolean enabled) { for(Component child:c.getComponents()){ if(child instanceof JButton && child!=login && child!=tutorial) child.setEnabled(enabled); if(child instanceof Container) enableButtons((Container)child,enabled); } }
    private void info(String message) {JOptionPane.showMessageDialog(this,message);}
    private void error(Throwable e) {JOptionPane.showMessageDialog(this,e.getMessage(),"Ошибка",JOptionPane.ERROR_MESSAGE);}

    private void startTutorial() {
        tutorialCancelled=false;
        // Полный последовательный тур по вкладкам и основным действиям.
        tabs.setSelectedIndex(0); tutorialStep(login,"1/12. Вход. Укажите адрес Java-сервера, порт, логин и пароль, затем нажмите «Войти». После успешного входа таблицы загрузятся автоматически.");
        tabs.setSelectedIndex(1); tutorialStep(stock,"2/12. «Остатки». Здесь показаны склад, товар, артикул, минимальный остаток, фактическое количество, резерв и доступный остаток. Кнопка «Обновить» перечитывает данные из MySQL; три кнопки экспорта сохраняют текущую таблицу.");
        tabs.setSelectedIndex(2); tutorialStep(low,"3/12. «Дефицит». Здесь находятся позиции, у которых количество ниже минимального остатка. Поле «Докупить» показывает недостающее количество до минимального уровня.");
        tabs.setSelectedIndex(3); tutorialStep(analytics,"4/12. «Аналитика». Сводка по складам: количество товарных позиций, общее число единиц, число дефицитных позиций и зарезервированные единицы.");
        tabs.setSelectedIndex(4); tutorialStep(reorder,"5/12. «План закупок». Список поставщиков и товаров, которые нужно заказать. «Докупить» — это количество до минимального остатка, а не общий объём склада.");
        tabs.setSelectedIndex(5); tutorialStep(documents,"6/12. «Документы». Верхняя таблица содержит карточки документов: тип, статус, склады, контрагент, создатель и даты. Выберите строку и нажмите «Подробнее о документе», чтобы увидеть состав товара.");
        tabs.setSelectedIndex(0); tutorialStep(create,"7/12. «Создать документ». Кладовщик создаёт черновик прихода, расхода, перемещения, резерва или снятия резерва. Указываются склад, товар, количество и контрагент. Проведение выполняется отдельно.");
        tabs.setSelectedIndex(5); tutorialStep(approve,"8/12. «Провести». Руководитель проверяет черновик и проводит его. После проведения остатки и движения товаров изменяются в базе данных.");
        tutorialStep(cancel,"9/12. «Отменить черновик». Отмена доступна только для документа со статусом «Черновик» и не удаляет историю действий.");
        tabs.setSelectedIndex(6); tutorialStep(movements,"10/12. «Движения». История изменений количества: документ, склад, товар и изменение остатка. Это позволяет проверить результат проведения.");
        tabs.setSelectedIndex(8); tutorialStep(products,"11/12. «Товары». Администратор добавляет товар, задаёт артикул, единицу измерения и минимальный остаток. «Скрыть товар» убирает позицию из активного каталога без удаления истории.");
        tabs.setSelectedIndex(9); tutorialStep(audit,"12/12. «Аудит». Журнал входов и действий пользователей: создание, проведение и отмена документов, добавление пользователей и товаров. Он нужен для контроля ответственности.");
    }

    private void tutorialStep(Component target,String message) {
        if(tutorialCancelled)return;
        Color original=target.getBackground();target.setBackground(new Color(255,225,120));
        Color selection=null;
        if(target instanceof JTable && ((JTable)target).getRowCount()>0) {
            JTable table=(JTable)target;
            selection=table.getSelectionBackground();table.setSelectionBackground(new Color(255,215,80));
            table.setRowSelectionInterval(0,0);
        }
        try {
            JDialog dialog=new JDialog(this,"Обучение",true);
            dialog.setLayout(new BorderLayout(8,8));
            JTextArea text=new JTextArea(message,8,58);text.setLineWrap(true);text.setWrapStyleWord(true);text.setEditable(false);text.setFont(text.getFont().deriveFont(text.getFont().getSize2D()+4f));
            text.setBorder(BorderFactory.createEmptyBorder(12,12,12,12));
            JScrollPane guideScroll=new JScrollPane(text);guideScroll.setPreferredSize(new Dimension(620,220));dialog.add(guideScroll,BorderLayout.CENTER);
            JButton exit=new JButton("Выйти из обучения"); exit.addActionListener(e->{tutorialCancelled=true;dialog.dispose();});
            JButton next=new JButton("Понятно / далее");next.addActionListener(e->dialog.dispose());
            JButton restart=new JButton("Начать заново"); restart.addActionListener(e->{tutorialCancelled=true;dialog.dispose();SwingUtilities.invokeLater(this::startTutorial);});
            JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT));actions.add(restart);actions.add(exit);actions.add(next);dialog.add(actions,BorderLayout.SOUTH);dialog.pack();
            dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
            dialog.addWindowListener(new java.awt.event.WindowAdapter(){public void windowClosing(java.awt.event.WindowEvent e){tutorialCancelled=true;dialog.dispose();}});
            Point p=target.getLocationOnScreen();
            if(target instanceof JTable && ((JTable)target).getRowCount()>0)
                p.translate(0,((JTable)target).getCellRect(0,0,true).y);
            Rectangle screen=dialog.getGraphicsConfiguration().getBounds();
            Insets insets=Toolkit.getDefaultToolkit().getScreenInsets(dialog.getGraphicsConfiguration());
            screen=new Rectangle(screen.x+insets.left,screen.y+insets.top,screen.width-insets.left-insets.right,screen.height-insets.top-insets.bottom);
            int x=Math.min(p.x+target.getWidth()+10,screen.x+screen.width-dialog.getWidth());
            int y=Math.min(p.y,screen.y+screen.height-dialog.getHeight());
            dialog.setLocation(Math.max(screen.x,x),Math.max(screen.y,y));dialog.setVisible(true);
        } finally {target.setBackground(original);if(selection!=null)((JTable)target).setSelectionBackground(selection);}
    }
}
