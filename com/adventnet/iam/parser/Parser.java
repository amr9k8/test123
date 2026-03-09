package com.adventnet.iam.parser;

import com.adventnet.iam.security.IAMSecurityException;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.iam.security.VcardProperty;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.util.LinkedList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;

public class Parser {
   private static final Logger LOGGER = Logger.getLogger(Parser.class.getName());

   public static List<VcardProperty> parseVcard(String parameterValue, String lineDelimiter, String keyValueDelimiter, int splitLimit) {
      List<VcardProperty> vcardArrayPropertyList = new LinkedList<>();
      String keyName = null;
      String value = null;
      VcardProperty vcardProperty = null;
      String[] lines = parameterValue.split(lineDelimiter);

      for (String line : lines) {
         line = line.trim();
         if (!line.isEmpty()) {
            if (line.contains(keyValueDelimiter)) {
               String[] results = line.split(keyValueDelimiter, splitLimit);
               keyName = results[0].trim();
               value = SecurityUtil.isValid(results[1]) ? results[1].trim() : " ";
               vcardProperty = new VcardProperty(keyName, value);
               if (!SecurityUtil.isValid(keyName)) {
                  LOGGER.log(Level.SEVERE, "Invalid key/value is not allowed key=\"{0}\" in the vcardObject \"{1}\" ", new Object[]{keyName, parameterValue});
                  throw new IAMSecurityException("VCARD/VCARDARRAY PARSE ERROR");
               }

               vcardArrayPropertyList.add(vcardProperty);
            } else {
               if (!SecurityUtil.isValid(keyName) || "BEGIN".equals(keyName) || "END".equals(keyName)) {
                  LOGGER.log(Level.SEVERE, " Valid Vcard Object/Array must start with the BEGIN:VCARD and end with END:VCARD \n");
                  throw new IAMSecurityException("VCARD/VCARDARRAY PARSE ERROR");
               }

               vcardProperty.setValue(vcardProperty.getValue() + line);
            }
         }
      }

      return vcardArrayPropertyList;
   }

   public static Properties parseProperties(String parameterValue) throws IOException {
      Properties parsedProperties = new Properties();
      parsedProperties.load(new StringReader(parameterValue));
      return parsedProperties;
   }

   public static CSVParser parseCSV(String parameterValue, CSVFormat csvFormat) throws IOException {
      Reader reader = new StringReader(parameterValue);
      return new CSVParser(reader, csvFormat);
   }
}
