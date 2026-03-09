package com.adventnet.persistence.xml;

import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.persistence.DataAccessException;
import java.io.IOException;
import java.net.URL;
import java.util.List;
import java.util.Map;
import org.xml.sax.SAXException;

public class XmlParserUtil {
   public static Map<String, String> getGeneratedPatternVsDefinedPattern(List<URL> urls, Map patternVsValue) throws SAXException, IOException, DataAccessException {
      return Xml2DoConverter.getXmlParserObject(true).getPatterns(urls, patternVsValue, false);
   }

   public static Object getDynamicValue(String tableName, String columnName, String columnValue, Map tbNameVsRowList) throws DynamicValueHandlingException, MetaDataException, DataAccessException {
      return Xml2DoConverter.getXmlParserObject(true).getDynamicValue(tableName, columnName, columnValue, tbNameVsRowList);
   }
}
