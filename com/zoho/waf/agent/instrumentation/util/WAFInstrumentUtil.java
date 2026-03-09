package com.zoho.waf.agent.instrumentation.util;

import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.instrumentation.WAFJavaClass;
import com.zoho.waf.agent.instrumentation.WAFJavaInstrumentation;
import com.zoho.waf.core.util.StreamUtil;
import com.zoho.waf.instrumentation.WAFInstrument;
import com.zoho.waf.instrumentation.WAFInstrumentException;
import com.zoho.waf.instrumentation.WAFInstrument.InstrumentType;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.XMLUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.XMLDataFormat;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.SAXException;

public class WAFInstrumentUtil {
   private static final Logger LOGGER = Logger.getLogger(WAFInstrumentUtil.class.getName());

   public static void loadJavaInstrumentationConfig(WAFJavaInstrumentation javaInstrumentation) throws WAFAgentException {
      try {
         if (WAFCommonUtil.isWAFInstrumentLoaded()) {
            WAFInstrument.add(javaInstrumentation.getInstrumentType(), javaInstrumentation.getInstrumentClasses());
            LOGGER.log(Level.INFO, "Instrument config load was successed");
         } else {
            LOGGER.log(Level.INFO, "Instrument config load failed due instrumentation agent not loaded.");
         }
      } catch (WAFInstrumentException var2) {
         LOGGER.log(Level.SEVERE, "Instrumentation failed", (Throwable)var2);
         throw new WAFAgentException(WAFAgentException.WAFAgentErrorCode.JAVA_INSTRUMENTATION_INITIALIZATION_FAILED, var2);
      }
   }

   public static void initConfigFromFile(File instrumentConfigFile) {
      try {
         Map<InstrumentType, List<WAFJavaClass>> instrumentConfigs = xmlToConfig(new FileInputStream(instrumentConfigFile));
         if (instrumentConfigs != null) {
            try {
               for (InstrumentType type : instrumentConfigs.keySet()) {
                  WAFInstrument.add(type, instrumentConfigs.get(type));
               }

               LOGGER.log(Level.INFO, "Instrument config load was successed");
            } catch (WAFInstrumentException var4) {
               LOGGER.log(Level.SEVERE, "Instrumentation failed", (Throwable)var4);
            }
         } else {
            LOGGER.log(Level.SEVERE, "Instrument config load failed");
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Instrument config load failed", (Throwable)var5);
      }
   }

   public static Map<InstrumentType, List<WAFJavaClass>> xmlToConfig(InputStream inputStream) throws SAXException, IOException {
      Document doc = XMLUtil.parse(StreamUtil.convertInputStreamAsStringWithTrim(inputStream));
      Element wafInstrumentsEle = doc.getDocumentElement();
      Map<InstrumentType, List<WAFJavaClass>> typeToInstrumentClasses = new HashMap<>();
      List<Element> wafInstrumentElements = XMLUtil.getChildElementsByTagName(wafInstrumentsEle, "waf-java-instrumentation");
      if (wafInstrumentElements != null && !wafInstrumentElements.isEmpty()) {
         for (Element wafInstrumentEle : wafInstrumentElements) {
            InstrumentType type = wafInstrumentEle.hasAttribute("type")
               ? InstrumentType.valueOf(StringUtil.toUpperCase(wafInstrumentEle.getAttribute("type")))
               : InstrumentType.BYTE;
            List<WAFJavaClass> instrumentClasses = typeToInstrumentClasses.computeIfAbsent(type, k -> {
               return new ArrayList<>();
            });

            for (Element classElement : XMLUtil.getChildElementsByTagName(wafInstrumentEle, "java-class")) {
               DataFormat ro = new XMLDataFormat(classElement);
               WAFJavaClass instrumentClass = new WAFJavaClass(ro);
               instrumentClasses.add(instrumentClass);
            }
         }
      }

      return typeToInstrumentClasses;
   }

   public static Class<?> classForName(String className, ClassLoader classLoader) {
      if (className == null) {
         return null;
      } else {
         try {
            return com.zoho.waf.instrumentation.util.WAFInstrumentUtil.classForName(className, classLoader);
         } catch (ClassNotFoundException var3) {
            return null;
         }
      }
   }

   public static String getSignature(String signature) {
      return signature == null ? "()" : com.zoho.waf.instrumentation.util.WAFInstrumentUtil.getSignature(signature);
   }

   public static void main(String[] args) throws FileNotFoundException, SAXException, IOException {
      File instrumentConfigFile = new File("/home/local/ZOHOCORP/anand-8434/development/repository/appsense/webapps/appsense/WEB-INF/conf/waf-instruments.xml");
      initConfigFromFile(instrumentConfigFile);
      URL url = new URL("http://localhost:8080");
      HttpURLConnection httpCon = (HttpURLConnection)url.openConnection();
      httpCon.getResponseCode();
   }
}
