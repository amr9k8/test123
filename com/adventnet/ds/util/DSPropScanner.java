package com.adventnet.ds.util;

import com.adventnet.iam.security.SecurityUtil;
import com.zoho.mickey.api.TransformerFactoryUtil;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;
import org.w3c.dom.Attr;
import org.w3c.dom.CDATASection;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.w3c.dom.Text;

public class DSPropScanner {
   private HashMap mapProperties = new HashMap();
   public static final Logger LOGGER = Logger.getLogger(DSPropScanner.class.getName());
   private Element properties;

   private Map getProperties() {
      return this.mapProperties;
   }

   private void visitElement_config_property(Element element) {
      String attName = null;
      String value = null;
      NamedNodeMap attrs = element.getAttributes();

      for (int i = 0; i < attrs.getLength(); i++) {
         Attr attr = (Attr)attrs.item(i);
         if (attr.getName().equals("name")) {
            attName = attr.getValue();
            this.mapProperties.put(attName, null);
         }
      }

      NodeList nodes = element.getChildNodes();

      for (int ix = 0; ix < nodes.getLength(); ix++) {
         Node node = nodes.item(ix);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
            case 2:
            case 5:
            case 6:
            case 7:
            default:
               break;
            case 3:
               value = ((Text)node).getData();
               this.mapProperties.put(attName, value);
               break;
            case 4:
               LOGGER.fine("CDATA :" + ((CDATASection)node).getData());
         }
      }
   }

   private void enhanceProperties() {
      if (this.mapProperties.get("ConnectionURL") == null) {
         this.mapProperties.put("ConnectionURL", this.mapProperties.get("Database"));
      }
   }

   private void visitProperties() {
      NodeList nodes = this.properties.getChildNodes();
      int i = 0;

      while (i < nodes.getLength()) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               if (nodeElement.getTagName().equals("config-property")) {
                  this.visitElement_config_property(nodeElement);
               }
            case 4:
            case 7:
            default:
               i++;
         }
      }
   }

   public Map parseDS(String dsFile) throws Exception {
      return this.parseDS(dsFile, "stylesheets/ConnectionFactoryTemplate.xsl");
   }

   public Map parseDSElement(Element elem) {
      this.properties = elem;
      this.visitProperties();
      this.enhanceProperties();
      return this.getProperties();
   }

   public Map parseDS(String dsFile, String styleSheet) throws Exception {
      File f = new File(dsFile);
      InputStream ris = Thread.currentThread().getContextClassLoader().getResourceAsStream(styleSheet);
      StreamSource streamSource = new StreamSource(ris);
      TransformerFactory tFactory = TransformerFactoryUtil.newInstance();
      Transformer transformer = tFactory.newTransformer(streamSource);
      ByteArrayOutputStream bout = new ByteArrayOutputStream();
      transformer.transform(new StreamSource(f), new StreamResult(bout));
      ByteArrayInputStream bis = new ByteArrayInputStream(bout.toByteArray());
      Document document = SecurityUtil.createDocumentBuilder(true, false, null).parse(bis);
      bout.close();
      bis.close();
      NodeList nlist = document.getElementsByTagName("properties");
      Node pn = nlist.item(0);
      this.properties = (Element)pn;
      this.visitProperties();
      this.enhanceProperties();
      return this.getProperties();
   }

   public static void main(String[] arg) throws Exception {
      DSPropScanner scanner = new DSPropScanner();
      LOGGER.log(Level.FINE, String.valueOf(scanner.parseDS(arg[0])));
   }
}
