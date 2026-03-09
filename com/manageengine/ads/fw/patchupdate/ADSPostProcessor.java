package com.manageengine.ads.fw.patchupdate;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.ConfigurationParser;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.util.ConnectionUtil;
import com.manageengine.ads.fw.util.ProductAccessHostHandler;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.json.JSONArray;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public class ADSPostProcessor {
   private static String productHome = UpdateUtil.getProductHome();
   private static final Logger LOGGER = Logger.getLogger(ADSPostProcessor.class.getName());

   public static void updatePresistanceConfigurationBackup() throws Exception {
      String customerConfig = productHome + File.separator + "conf" + File.separator + "customer-config.xml";
      String oldCustomerConfig = productHome + File.separator + "conf" + File.separator + "customer-config.xml.old";
      UpdateUtil.copyFile(new File(customerConfig), new File(oldCustomerConfig));
      String oldPeristanceConfig = productHome
         + File.separator
         + "conf"
         + File.separator
         + "Persistence"
         + File.separator
         + "persistence-configurations.xml.old";
      HashMap<String, String> oldconfNameVsValue = new HashMap<>();
      ConfigurationParser parser = new ConfigurationParser(oldPeristanceConfig);
      oldconfNameVsValue.putAll(parser.getConfigurationValues());
      DocumentBuilderFactory docFactory = DocumentBuilderFactory.newInstance();
      DocumentBuilder docBuilder = docFactory.newDocumentBuilder();
      Document doc = docBuilder.parse(new FileInputStream(oldCustomerConfig));
      doc.setXmlStandalone(true);
      NodeList attributes = doc.getElementsByTagName("configuration");

      for (int i = 0; i < attributes.getLength(); i++) {
         Element ele = (Element)attributes.item(i);
         String attributeName = ele.getAttribute("name");
         ele.setAttribute("value", oldconfNameVsValue.get(attributeName));
      }

      doc.getDocumentElement().normalize();
      TransformerFactory tfac = TransformerFactory.newInstance();
      tfac.setAttribute("indent-number", new Integer(4));
      Transformer transformer = tfac.newTransformer();
      transformer.setOutputProperty("indent", "yes");
      transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4");
      DOMSource doms = new DOMSource(doc);
      StreamResult stream = new StreamResult(new FileOutputStream(oldCustomerConfig, false));
      transformer.transform(doms, stream);
      UpdateUtil.deleteFiles(new JSONArray().put(oldPeristanceConfig));
   }

   public static void migrateCustomAllowFrameUrls() throws DataAccessException {
      LOGGER.log(Level.INFO, "Going to migrate CUSTOM_ALLOW_FROM_FRAME_URLS to FwProductAccessHosts Table");
      String filterParamsTable = "ADSFilterParams";
      Criteria filterParamsCriteria = new Criteria(Column.getColumn(filterParamsTable, "PARAM_NAME"), "CUSTOM_ALLOW_FROM_FRAME_URLS", 0);
      DataObject dataObject = DataAccess.get(filterParamsTable, filterParamsCriteria);
      Row filterParamsRow = dataObject.getRow(filterParamsTable);
      if (filterParamsRow != null) {
         LOGGER.log(Level.INFO, "Filter Param Found, Migration starts for Custom Hosts");
         HashSet<String> customHosts = new HashSet<>();

         for (String frameUrl : filterParamsRow.get("PARAM_VALUE").toString().split("\\s+")) {
            LOGGER.log(Level.INFO, "Parsing Custom URI \"{0}\" from FilterParams", new String[]{frameUrl});
            customHosts.add(URI.create(frameUrl).getHost());
         }

         DataObject newHosts = new WritableDataObject();
         Iterator productIterator = DataAccess.get("ADSProductDetails", (Criteria)null).getRows("ADSProductDetails");

         while (productIterator.hasNext()) {
            Row adsProductDetailsRow = (Row)productIterator.next();
            Long productId = (Long)adsProductDetailsRow.get("PRODUCT_ID");
            String productHost = (String)adsProductDetailsRow.get("HOST");

            for (String customHost : customHosts) {
               try {
                  if (ConnectionUtil.hasSameHostAddress(customHost, productHost)) {
                     newHosts.addRow(ProductAccessHostHandler.constructHostRow(productId, customHost, null, true));
                  }
               } catch (UnknownHostException var13) {
                  LOGGER.log(Level.SEVERE, "Unable to Find the Proper DNS Entries for Custom Host {0}", new String[]{customHost});
               }
            }
         }

         if (!newHosts.isEmpty()) {
            DataAccess.add(newHosts);
         }
      }
   }
}
