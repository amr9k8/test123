package com.adventnet.persistence.xml;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.zoho.conf.Configuration;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.net.URL;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

public class Xml2DoConverter {
   private static String xmlParserClass = Configuration.getString("com.adventnet.persistence.xml.XmlParser");
   private static final Logger LOGGER = Logger.getLogger(Xml2DoConverter.class.getName());

   public static DataObject transformIgnoringDVH(String xmlFileName) throws SAXException, IOException, DataAccessException {
      return getXmlParserObject(false).transform(xmlFileName);
   }

   public static DataObject transformIgnoringDVH(InputSource input) throws SAXException, IOException, DataAccessException {
      return getXmlParserObject(false).transform(input);
   }

   public static DataObject transform(String xmlFileName) throws SAXException, IOException, DataAccessException {
      return getXmlParserObject(true).transform(xmlFileName);
   }

   public static DataObject transform(String xmlFileName, boolean handleEnDecryption) throws SAXException, IOException, DataAccessException {
      XmlParser parser = getXmlParserObject(true);
      parser.handleEnDecryption(handleEnDecryption);
      return parser.transform(xmlFileName);
   }

   public static DataObject transform(String xmlFileName, Properties securityProperties) throws SAXException, IOException, DataAccessException {
      return getXmlParserObject(true).transform(xmlFileName, securityProperties);
   }

   public static DataObject transform(InputSource input) throws SAXException, IOException, DataAccessException {
      return getXmlParserObject(true).transform(input);
   }

   public static DataObject transform(InputSource input, Properties securityProperties) throws SAXException, IOException, DataAccessException {
      return new XmlParser(true).transform(input, securityProperties);
   }

   public static DataObject transform(URL url) throws SAXException, IOException, DataAccessException {
      return getXmlParserObject(true).transform(url);
   }

   public static DataObject transform(URL url, Properties securityProperties) throws SAXException, IOException, DataAccessException {
      return new XmlParser(true).transform(url, securityProperties);
   }

   public static DataObject transform(URL url, boolean dumpUVH) throws SAXException, IOException, DataAccessException {
      return getXmlParserObject(true).transform(url, null, dumpUVH);
   }

   public static DataObject transform(URL url, boolean dumpUVH, String moduleName) throws SAXException, IOException, DataAccessException {
      return new XmlParser(true).transform(url, null, dumpUVH, moduleName);
   }

   public static DataObject transform(URL url, boolean dumpUVH, Map patternVsValue) throws SAXException, IOException, DataAccessException {
      return getXmlParserObject(true).transform(url, patternVsValue, dumpUVH);
   }

   public static DataObject transform(InputSource input, URL inputURL, boolean dumpUVH, Map patternVsValue) throws SAXException, IOException, DataAccessException {
      return getXmlParserObject(true).transform(input, inputURL, patternVsValue, dumpUVH);
   }

   public static Map getPatternVsValue(Long confFileID) throws DataAccessException {
      Map uvhMap = new HashMap(5);
      DataObject uvhValuesDO = DataAccess.get("UVHValues", new Criteria(Column.getColumn("UVHValues", "FILEID"), confFileID, 0));
      Iterator iterator = uvhValuesDO.getRows("UVHValues");
      if (!iterator.hasNext()) {
         return null;
      } else {
         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            Long genValue = (Long)row.get(4);
            String pattern = (String)row.get(3);
            uvhMap.put(pattern, genValue);
         }

         return uvhMap;
      }
   }

   static XmlParser getXmlParserObject(boolean usedvh) {
      try {
         if (xmlParserClass != null) {
            Constructor c = Class.forName(xmlParserClass).getConstructor(boolean.class);
            return (XmlParser)c.newInstance(usedvh);
         }
      } catch (Exception var2) {
         LOGGER.log(Level.INFO, "Exception while getting xmlParserObject.", (Throwable)var2);
      }

      return new XmlParser(usedvh);
   }
}
