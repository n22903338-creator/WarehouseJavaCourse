package by.bsuir.warehouse.client;

import javax.swing.*;
import javax.swing.table.TableModel;
import java.awt.Component;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

/** Lightweight dependency-free exports: HTML opens in Excel, RTF opens in Word, PDF is a valid printable report. */
public final class ExportUtil {
    private ExportUtil() {}

    public static void export(JTable table, String title, Component parent) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Сохранить отчёт: " + title);
        String defaultExt = title.endsWith("— Word") ? ".doc" : title.endsWith("— PDF") ? ".pdf" : ".xls";
        chooser.setSelectedFile(new File(safe(title) + defaultExt));
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) return;
        File chosen = chooser.getSelectedFile();
        String name = chosen.getName().toLowerCase();
        try {
            if (title.endsWith("— Word")) writeRtf(table, title, ensureExt(chosen, ".doc"));
            else if (title.endsWith("— PDF")) writePdf(table, title, ensureExt(chosen, ".pdf"));
            else if (name.endsWith(".doc") || name.endsWith(".rtf")) writeRtf(table, title, chosen);
            else if (name.endsWith(".pdf")) writePdf(table, title, chosen);
            else writeExcelHtml(table, title, ensureExt(chosen, ".xls"));
            JOptionPane.showMessageDialog(parent, "Отчёт сохранён:\n" + chosen.getAbsolutePath());
        } catch (IOException e) { JOptionPane.showMessageDialog(parent, e.getMessage(), "Ошибка экспорта", JOptionPane.ERROR_MESSAGE); }
    }

    private static File ensureExt(File f, String ext) { return f.getName().toLowerCase().endsWith(ext) ? f : new File(f.getParentFile(), f.getName()+ext); }
    private static String safe(String s) { return s.replaceAll("[^A-Za-zА-Яа-я0-9 _-]", "_"); }
    private static String html(String s) { return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;"); }

    private static void writeExcelHtml(JTable table, String title, File file) throws IOException {
        TableModel m=table.getModel();
        try(Writer w=new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            w.write("<html><head><meta charset='UTF-8'><style>table{border-collapse:collapse}th,td{border:1px solid #999;padding:5px}th{background:#d9eaf7}</style></head><body><h2>"+html(title)+"</h2><table><tr>");
            for(int c=0;c<m.getColumnCount();c++)w.write("<th>"+html(String.valueOf(m.getColumnName(c)))+"</th>");
            w.write("</tr>");
            for(int r=0;r<m.getRowCount();r++){w.write("<tr>");for(int c=0;c<m.getColumnCount();c++)w.write("<td>"+html(String.valueOf(m.getValueAt(r,c)))+"</td>");w.write("</tr>");}
            w.write("</table></body></html>");
        }
    }

    private static void writeRtf(JTable table, String title, File file) throws IOException {
        TableModel m=table.getModel();
        try(Writer w=new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            w.write("{\\rtf1\\ansi\\deff0{\\fonttbl{\\f0 Calibri;}}\\viewkind4\\landscape\\paperw16840\\paperh11900\\margl500\\margr500\\f0\\fs18 ");w.write(rtf(title)+"\\par\\par ");
            int[] widths=columnWidths(m, 15000); int total=0; for(int x:widths) total+=x;
            for(int r=-1;r<m.getRowCount();r++){w.write("\\trowd\\trgaph80\\trleft0");int pos=0;for(int c=0;c<m.getColumnCount();c++){pos+=widths[c];w.write("\\clvertalt\\clbrdrt\\brdrs\\clbrdrb\\brdrs\\clbrdrl\\brdrs\\clbrdrr\\brdrs\\cellx"+pos);}w.write("\\pard\\intbl ");if(r<0)w.write("\\b ");for(int c=0;c<m.getColumnCount();c++){String v=r<0?m.getColumnName(c):String.valueOf(m.getValueAt(r,c));w.write(rtf(v)+"\\cell ");}if(r<0)w.write("\\b0");w.write("\\row\\pard ");} w.write("}");
        }
    }
    private static int[] columnWidths(TableModel m,int target){int n=Math.max(1,m.getColumnCount());int[] a=new int[n];int sum=0;for(int c=0;c<n;c++){String h=m.getColumnName(c).toLowerCase();int max=m.getColumnName(c).length();for(int r=0;r<m.getRowCount();r++)max=Math.max(max,String.valueOf(m.getValueAt(r,c)).length());int min=h.contains("дата")||h.contains("время")?1450:(h.contains("номер")||h.equals("id")?850:950);a[c]=Math.max(min,Math.min(2300,max*70+180));sum+=a[c];}for(int c=0;c<n;c++)a[c]=Math.max(700,(int)Math.round((double)a[c]*target/sum));int total=0;for(int x:a)total+=x;a[n-1]+=target-total;return a;}
    private static String wrap(String s,int width){StringBuilder b=new StringBuilder();for(String part:s.split("\\r?\\n")){String x=part;while(x.length()>width){b.append(x,0,width).append("\n");x=x.substring(width);}b.append(x).append(" ");}return b.toString();}
    private static String rtf(String s){StringBuilder b=new StringBuilder();for(char c:s.toCharArray()){if(c=='\\')b.append("\\\\");else if(c=='{')b.append("\\{");else if(c=='}')b.append("\\}");else if(c=='\n')b.append("\\line ");else if(c>127)b.append("\\u").append((short)c).append('?');else b.append(c);}return b.toString();}

    private static void writePdf(JTable table, String title, File file) throws IOException {
        File fontFile=new File("C:/Windows/Fonts/arial.ttf");
        if(!fontFile.exists()) { writePdfLegacy(table,title,file); return; }
        TableModel m=table.getModel();
        try(PDDocument doc=new PDDocument()) {
            PDType0Font font=PDType0Font.load(doc,fontFile);
            int cols=Math.max(1,m.getColumnCount()); PDRectangle landscape=new PDRectangle(PDRectangle.A4.getHeight(),PDRectangle.A4.getWidth()); float margin=28, tableWidth=landscape.getWidth()-margin*2; int[] cw=columnWidths(m,15000); float[] widths=new float[cols]; for(int i=0;i<cols;i++)widths[i]=tableWidth*cw[i]/15000f;
            PDPage page=new PDPage(landscape); doc.addPage(page); PDPageContentStream cs=new PDPageContentStream(doc,page); float y=landscape.getHeight()-margin;
            cs.setFont(font,10); cs.beginText(); cs.newLineAtOffset(margin,y); cs.showText(title); cs.endText(); y-=22;
            for(int r=-1;r<m.getRowCount();r++){List<String[]> lines=new ArrayList<>();int maxLines=1;for(int c=0;c<cols;c++){String v=r<0?m.getColumnName(c):String.valueOf(m.getValueAt(r,c));String[] ls=splitForPdf(v,font, r<0?8:7,widths[c]-6);lines.add(ls);maxLines=Math.max(maxLines,ls.length);}float rowH=maxLines*(r<0?12:10)+6;if(y-rowH<margin){cs.close();page=new PDPage(landscape);doc.addPage(page);cs=new PDPageContentStream(doc,page);y=landscape.getHeight()-margin;}
                float x=margin;cs.setLineWidth(.35f);for(int c=0;c<cols;c++){cs.addRect(x,y-rowH,widths[c],rowH);cs.stroke();cs.setFont(font,r<0?8:7);String[] ls=lines.get(c);for(int k=0;k<ls.length;k++){cs.beginText();cs.newLineAtOffset(x+3,y-11-k*(r<0?12:10));cs.showText(ls[k]);cs.endText();}x+=widths[c];}y-=rowH; }
            cs.close();doc.save(file);
        }
    }
    private static String[] splitForPdf(String s,PDType0Font font,float size,float maxW)throws IOException{List<String> out=new ArrayList<>();for(String line:s.split("\\r?\\n")){String cur="";for(String word:line.split(" ")){if(font.getStringWidth(word)/1000f*size>maxW){if(!cur.isEmpty()){out.add(cur);cur="";}String part="";for(char ch:word.toCharArray()){String test=part+ch;if(font.getStringWidth(test)/1000f*size>maxW&&!part.isEmpty()){out.add(part);part="";}part+=ch;}cur=part;continue;}String test=cur.isEmpty()?word:cur+" "+word;if(font.getStringWidth(test)/1000f*size>maxW&&!cur.isEmpty()){out.add(cur);cur=word;}else cur=test;}if(!cur.isEmpty())out.add(cur);}return out.isEmpty()?new String[]{""}:out.toArray(new String[0]);}

    private static void writePdfLegacy(JTable table, String title, File file) throws IOException {
        StringBuilder text=new StringBuilder(title).append("\n");TableModel m=table.getModel();
        for(int c=0;c<m.getColumnCount();c++)text.append(m.getColumnName(c)).append(c+1<m.getColumnCount()?" | ":"\n");
        for(int r=0;r<m.getRowCount();r++){for(int c=0;c<m.getColumnCount();c++)text.append(m.getValueAt(r,c)).append(c+1<m.getColumnCount()?" | ":"\n");}
        String[] lines=text.toString().split("\n");StringBuilder stream=new StringBuilder("BT /F1 10 Tf 45 780 Td ");
        for(int i=0;i<lines.length;i++){if(i>0)stream.append("0 -15 Td ");stream.append("(").append(pdfAscii(lines[i])).append(") Tj ");}stream.append("ET");
        byte[] body=stream.toString().getBytes(StandardCharsets.ISO_8859_1);ByteArrayOutputStream out=new ByteArrayOutputStream();
        out.write("%PDF-1.4\n".getBytes(StandardCharsets.US_ASCII));int[] off=new int[6];
        off[1]=out.size();out.write("1 0 obj<< /Type /Catalog /Pages 2 0 R>>endobj\n".getBytes(StandardCharsets.US_ASCII));
        off[2]=out.size();out.write("2 0 obj<< /Type /Pages /Kids [3 0 R] /Count 1>>endobj\n".getBytes(StandardCharsets.US_ASCII));
        off[3]=out.size();out.write("3 0 obj<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources<< /Font<< /F1 4 0 R>>>> /Contents 5 0 R>>endobj\n".getBytes(StandardCharsets.US_ASCII));
        off[4]=out.size();out.write("4 0 obj<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica>>endobj\n".getBytes(StandardCharsets.US_ASCII));
        off[5]=out.size();out.write(("5 0 obj<< /Length "+body.length+">>stream\n").getBytes(StandardCharsets.US_ASCII));out.write(body);out.write("\nendstream endobj\n".getBytes(StandardCharsets.US_ASCII));
        int xref=out.size();out.write(("xref\n0 6\n0000000000 65535 f \n").getBytes(StandardCharsets.US_ASCII));for(int i=1;i<=5;i++)out.write(String.format("%010d 00000 n \n",off[i]).getBytes(StandardCharsets.US_ASCII));out.write(("trailer<< /Size 6 /Root 1 0 R>>\nstartxref\n"+xref+"\n%%EOF").getBytes(StandardCharsets.US_ASCII));try(OutputStream f=new FileOutputStream(file)){f.write(out.toByteArray());}
    }
    private static String pdfAscii(String s){StringBuilder b=new StringBuilder();for(char c:s.toCharArray()){if(c>=32&&c<=126)b.append(c);else b.append(translit(c));}return b.toString().replace("\\","\\\\").replace("(","\\(").replace(")","\\)");}
    private static char translit(char c){String ru="АБВГДЕЁЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯабвгдеёжзийклмнопрстуфхцчшщъыьэюя";String la="ABVGDEEJZIJKLMNOPRSTUFKHCCHSHCHY'Y'EUYAabvgdeejzijklmnoprstufkhcchshchy'y'eyuya";int i=ru.indexOf(c);return i>=0?la.charAt(Math.min(i,la.length()-1)):'?';}
}
