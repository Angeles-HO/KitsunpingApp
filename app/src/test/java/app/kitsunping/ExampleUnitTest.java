package app.kitsunping;

import java.io.File;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * @see <a href="http://d.android.com/tools/testing">Testing documentation</a>
 */
public class ExampleUnitTest {
    @Test
    public void addition_isCorrect() {
        org.junit.Assert.assertEquals(4, 2 + 2);
    }

    @Test
    public void translations_have_matching_keys_and_format_arguments() throws Exception {
        Map<String, Set<String>> english = readStrings("src/main/res/values/strings.xml");
        Map<String, Set<String>> spanish = readStrings("src/main/res/values-es/strings.xml");
        org.junit.Assert.assertEquals(english.keySet(), spanish.keySet());
        for (String name : english.keySet()) {
            org.junit.Assert.assertEquals("Format arguments for " + name, english.get(name), spanish.get(name));
        }
    }

    private static Map<String, Set<String>> readStrings(String path) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        NodeList entries = factory.newDocumentBuilder().parse(new File(path)).getElementsByTagName("string");
        Pattern format = Pattern.compile("%\\d+\\$[a-zA-Z]");
        Map<String, Set<String>> strings = new HashMap<>();
        for (int index = 0; index < entries.getLength(); index++) {
            Element entry = (Element) entries.item(index);
            if ("false".equals(entry.getAttribute("translatable"))) continue;
            String name = entry.getAttribute("name");
            Set<String> arguments = new HashSet<>();
            Matcher matcher = format.matcher(entry.getTextContent());
            while (matcher.find()) arguments.add(matcher.group());
            org.junit.Assert.assertNull("Duplicate resource: " + name, strings.put(name, arguments));
        }
        return strings;
    }
}