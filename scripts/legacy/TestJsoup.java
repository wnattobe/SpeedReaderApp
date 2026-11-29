import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.parser.Parser;

public class TestJsoup {
    public static void main(String[] args) {
        String xml = "<package><manifest><item href=\"Images/varlik-fareler-ve-insanlar.jpg\" media-type=\"image/jpeg\"/></manifest></package>";
        Document doc = Jsoup.parse(xml, \"\", Parser.xmlParser());
        System.out.println(\"Match: \" + doc.select(\"item[media-type^=image/]\").size());
    }
}
