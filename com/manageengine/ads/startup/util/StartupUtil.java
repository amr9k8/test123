package com.manageengine.ads.startup.util;

import com.adventnet.tools.prevalent.Indication;
import com.manageengine.ads.startup.process.StreamReader;
import com.zoho.framework.utils.OSCheckUtil;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Image;
import java.awt.Toolkit;
import java.awt.Window;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.net.InetAddress;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.json.JSONArray;
import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class StartupUtil {
   private static Logger logger = Logger.getLogger("StartLog");
   private static String productTagName = null;
   private static HashMap<String, HashMap<String, String>> adsProductInfos = null;
   private static StartupUtil startupUtil;
   private static Font defaultFont = null;
   public static final String HA_FOS = ".." + File.separator + "conf" + File.separator + "fos.conf";
   public static final String HA_MSSP = ".." + File.separator + "conf" + File.separator + "Persistence" + File.separator + "module-startstop-processors.xml";

   public void initSystemStreams(String logFileName) {
   }

   public static void executeCommand(String[] commands) {
      try {
         Process process = Runtime.getRuntime().exec(commands);
         StreamReader sr = new StreamReader(process, true, true);
         sr.startReading();
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   private void createLogDir() {
      File logDir = new File("./logs/");
      if (!logDir.exists()) {
         logDir.mkdir();
      }
   }

   public static StartupUtil getInstance() {
      if (startupUtil == null) {
         startupUtil = new StartupUtil();
      }

      return startupUtil;
   }

   public void printProperties(Properties props, PrintStream outStream) {
      Enumeration enu = props.propertyNames();

      while (enu.hasMoreElements()) {
         String name = enu.nextElement().toString();
         String value = props.getProperty(name);
         outStream.println("\t" + name + " = " + value);
      }

      outStream.println("");
   }

   public void printStr(String s) {
      logger.log(Level.INFO, s);
   }

   public void printErrStr(String s) {
      logger.log(Level.WARNING, s);
   }

   public void printChar(char c) {
      logger.log(Level.INFO, new Character(c).toString());
   }

   public void printCharErr(char c) {
      logger.log(Level.WARNING, new Character(c).toString());
   }

   public static void centerWindow(Window win) {
      Dimension scrSize = Toolkit.getDefaultToolkit().getScreenSize();
      int x = (scrSize.width - win.getWidth()) / 2;
      int y = (scrSize.height - win.getHeight()) / 2;
      win.setLocation(x, y);
   }

   public static String getString(String str) {
      return str;
   }

   public static Image loadImage(String fileName) {
      return Toolkit.getDefaultToolkit().getImage(fileName);
   }

   public static Font getDefaultFont() {
      if (defaultFont == null) {
         Document clientParamDocument = null;

         try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            DocumentBuilder dbuilder = factory.newDocumentBuilder();
            clientParamDocument = dbuilder.parse(new File("./conf/clientparameters.conf"));
         } catch (Exception var9) {
            var9.printStackTrace();
         }

         Element root = clientParamDocument.getDocumentElement();
         Node parameterNode = root.getElementsByTagName("PARAMETERS").item(0);
         Element parameterElem = (Element)parameterNode;
         String fontString = parameterElem.getAttribute("DEFAULT_FONT");
         StringTokenizer st = new StringTokenizer(fontString, ",");
         String family = st.nextToken();
         int style = Integer.parseInt(st.nextToken());
         int size = Integer.parseInt(st.nextToken());
         defaultFont = new Font(family, style, size);
      }

      return defaultFont;
   }

   public static void storeProperties(Properties newprops, String confFileName) {
      Properties props = new Properties();
      FileInputStream fis = null;
      FileOutputStream fos = null;

      try {
         if (new File(confFileName).exists()) {
            fis = new FileInputStream(confFileName);
            props.load(fis);
            fis.close();
         }

         Enumeration keys = newprops.propertyNames();

         while (keys.hasMoreElements()) {
            String key = (String)keys.nextElement();
            props.setProperty(key, newprops.getProperty(key));
         }

         fos = new FileOutputStream(confFileName);
         props.store(fos, null);
         fos.close();
      } catch (Exception var15) {
         logger.log(Level.WARNING, "Caught exception: " + var15);
      } finally {
         try {
            if (fis != null) {
               fis.close();
            }

            if (fos != null) {
               fos.close();
            }
         } catch (Exception var14) {
            var14.printStackTrace();
         }
      }
   }

   public static Properties getProperties(String confFileName) {
      Properties props = new Properties();
      FileInputStream fis = null;

      try {
         if (new File(confFileName).exists()) {
            fis = new FileInputStream(confFileName);
            props.load(fis);
            fis.close();
         }
      } catch (Exception var12) {
         logger.log(Level.WARNING, "Caught exception: " + var12);
      } finally {
         try {
            if (fis != null) {
               fis.close();
            }
         } catch (Exception var11) {
            var11.printStackTrace();
         }
      }

      return props;
   }

   public static String getProductURL(String prodTagName, Boolean... useLocalHost) throws Exception {
      String productUrl = null;
      Properties props = null;
      String basePath = System.getProperty("server.home") != null ? System.getProperty("server.home") : System.getProperty("product.home");
      String urlLocation = basePath + File.separator + "conf" + File.separator + "product_detail.conf";

      try {
         props = getProperties(urlLocation);
         if (!prodTagName.equals(getProductTagName())) {
            String productGUID = getProductInfoDetails(prodTagName, "GUID");
            String location = RegistryUtil.getInstalledLocation(productGUID);
            if (location != null) {
               urlLocation = location.trim() + File.separator + "conf" + File.separator + "product_detail.conf";
               props = getProperties(urlLocation);
            }
         }

         if (props.getProperty("PROTOCOL") != null) {
            String host = useLocalHost.length > 0 && useLocalHost[0] ? "localhost" : props.getProperty("HOST");
            productUrl = props.getProperty("PROTOCOL") + "://" + host + ":" + props.getProperty("PORT");
            String contextPathName = props.getProperty("CONTEXT");
            if (contextPathName != null && !contextPathName.equals("")) {
               if (!contextPathName.startsWith("/")) {
                  productUrl = productUrl.concat("/");
               }

               productUrl = productUrl.concat(contextPathName);
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return productUrl;
   }

   public static String getProductTagName() {
      if (productTagName == null) {
         String prodDetailLoc = System.getProperty("server.home") + File.separator + "conf" + File.separator + "product_detail.conf";
         Properties prodDetails = getProperties(prodDetailLoc);
         productTagName = prodDetails.getProperty("TAG_NAME");
      }

      return productTagName;
   }

   public static String getProductDetails(String key) {
      return getProductDetails(key, null);
   }

   public static String getProductDetails(String key, String confFileName) {
      if (confFileName == null) {
         confFileName = System.getProperty("server.home") + File.separator + "conf" + File.separator + "product_detail.conf";
      }

      if (new File(confFileName).exists()) {
         Properties props = getProperties(confFileName);
         if (props.getProperty(key) != null) {
            return props.getProperty(key);
         }
      }

      return null;
   }

   public static void setProductDetails(String key, String value) {
      String homeDir = System.getProperty("server.home");
      String confFileName = homeDir + File.separator + "conf" + File.separator + "product_detail.conf";
      Properties props = getProperties(confFileName);
      props.setProperty(key, value);
      storeProperties(props, confFileName);
   }

   public static boolean isRunningAsService(String homeDir) {
      try {
         String line = null;
         Process startUpModequery = null;
         if (homeDir == null) {
            homeDir = "..";
         }

         String wrapperConf = homeDir + File.separator + "conf" + File.separator + "wrapper.conf";
         Properties props = getProperties(wrapperConf);
         String productName = props.getProperty("wrapper.ntservice.name");
         startUpModequery = Runtime.getRuntime().exec("sc query \"" + productName + "\"");
         BufferedReader in = new BufferedReader(new InputStreamReader(startUpModequery.getInputStream()));

         while ((line = in.readLine()) != null) {
            if (line.contains("RUNNING")) {
               return true;
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return false;
   }

   public static boolean isHAEnabled() {
      try {
         File mssp = new File(HA_MSSP);
         if (mssp.exists()) {
            DocumentBuilderFactory docBF = DocumentBuilderFactory.newInstance();
            DocumentBuilder docB = docBF.newDocumentBuilder();
            Document doc = docB.parse(mssp);
            NodeList nodeList = doc.getElementsByTagName("ModuleStartStopProcessor");

            for (int i = 0; i < nodeList.getLength(); i++) {
               Node processNode = nodeList.item(i).getAttributes().getNamedItem("PROCESSOR_NAME");
               if (processNode != null && processNode.getNodeValue().equalsIgnoreCase("FOS")) {
                  return true;
               }
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in HAHandler.isHAEnabled() ->" + var7.getMessage());
      }

      return false;
   }

   public static String getPublicIp() {
      String publicIp = "localhost";
      FileInputStream fosFileStream = null;

      try {
         File fosFile = new File(HA_FOS);
         if (fosFile.exists()) {
            Properties fosConf = new Properties();
            fosFileStream = new FileInputStream(new File(HA_FOS));
            fosConf.load(fosFileStream);
            publicIp = fosConf.getProperty("publicIP.ipaddr");
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      } finally {
         if (fosFileStream != null) {
            try {
               fosFileStream.close();
            } catch (Exception var11) {
               var11.printStackTrace();
            }
         }
      }

      return publicIp;
   }

   public static String getDefaultProductURL(String urlStr) {
      try {
         String confFileName = System.getProperty("server.home") + File.separator + "conf" + File.separator + "default_product.conf";
         File defaultProduct = new File(confFileName);
         if (defaultProduct.exists()) {
            Properties props = getProperties(confFileName);
            if (props != null && props.getProperty("default.product.tagname") != null) {
               String defaultProductTagName = props.getProperty("default.product.tagname");
               logger.log(Level.INFO, "[StartupUtil] default.product.tagname = " + defaultProductTagName);
               String hostName = props.getProperty("default.product.host");
               if ("localhost".equalsIgnoreCase(hostName)) {
                  hostName = InetAddress.getLocalHost().getHostName();
               }

               urlStr = props.getProperty("default.product.protocol") + "://" + hostName + ":" + props.getProperty("default.product.port");
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return urlStr;
   }

   public static void deleteDefaultProductConf() {
      String confFileName = System.getProperty("server.home") + File.separator + "conf" + File.separator + "default_product.conf";
      File defaultProduct = new File(confFileName);
      if (defaultProduct.exists()) {
         defaultProduct.delete();
      }
   }

   public static void addParentProduct(String productName) {
      try {
         if (productName != null) {
            String confFileName = System.getProperty("server.home") + File.separator + "conf" + File.separator + "product_detail.conf";
            Properties currentProductProps = getProperties(confFileName);
            String parentProductNames = currentProductProps.getProperty("PARENT_PRODUCT", new JSONArray().toString());
            JSONArray parentProducts = new JSONArray(parentProductNames);

            for (int i = 0; i < parentProducts.length(); i++) {
               if (parentProducts.optString(i).equalsIgnoreCase(productName)) {
                  return;
               }
            }

            parentProducts.put(productName);
            setProductDetails("PARENT_PRODUCT", parentProducts.toString());
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, " Exception while adding ParentProduct in product_detail.conf :: ", var6.getMessage());
      }
   }

   public static void removeParentProduct(String productName) {
      try {
         if (productName != null) {
            String confFileName = System.getProperty("server.home") + File.separator + "conf" + File.separator + "product_detail.conf";
            Properties currentProductProps = getProperties(confFileName);
            String parentProductNames = currentProductProps.getProperty("PARENT_PRODUCT", new JSONArray().toString());
            JSONArray parentProducts = new JSONArray(parentProductNames);
            JSONArray newParentProducts = new JSONArray();

            for (int i = 0; i < parentProducts.length(); i++) {
               String cProductName = parentProducts.optString(i);
               if (cProductName != null && !cProductName.equalsIgnoreCase(productName)) {
                  newParentProducts.put(cProductName);
               }
            }

            setProductDetails("PARENT_PRODUCT", newParentProducts.toString());
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, " Exception while removing ParentProduct in product_detail.conf :: ", var8.getMessage());
      }
   }

   public static String getProductName(String productTagName) {
      String productName = null;

      try {
         String productGUID = getProductInfoDetails(productTagName, "GUID");
         String productLocation = RegistryUtil.getInstalledLocation(productGUID);
         if (productLocation != null) {
            String confFileName = productLocation.trim() + File.separator + "conf" + File.separator + "product.conf";
            Properties productProps = getProperties(confFileName);
            productName = productProps.getProperty("product.name", null);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, " Exception while getting ProductName :: " + productTagName + " :: ", (Throwable)var6);
      }

      return productName;
   }

   public static String getProductInfoDetails(String productTagName, String key) {
      String productInfoValue = null;

      try {
         HashMap<String, String> productInfoDetails = getProductInfoDetails(productTagName);
         if (productInfoDetails != null && productInfoDetails.containsKey(key)) {
            productInfoValue = productInfoDetails.get(key);
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, " Exception in getProductInfoDetails::TagName - " + productTagName + " Key::" + key, (Throwable)var4);
      }

      return productInfoValue;
   }

   public static HashMap getProductInfoDetails(String productTagName) {
      HashMap<String, String> productInfoDetails = null;

      try {
         if (adsProductInfos == null) {
            adsProductInfos = getProductInfoDetails();
         }

         if (adsProductInfos != null && adsProductInfos.containsKey(productTagName)) {
            productInfoDetails = adsProductInfos.get(productTagName);
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, " Exception in getProductInfoDetails::TagName - " + productTagName, (Throwable)var3);
      }

      return productInfoDetails;
   }

   public static HashMap getProductInfoDetails() {
      HashMap<String, HashMap<String, String>> productInfos = new HashMap<>();

      try {
         String productHome = System.getProperty("server.home") != null ? System.getProperty("server.home") : System.getProperty("product.home");
         File productInfoFile = new File(productHome + File.separator + "conf" + File.separator + "adsf" + File.separator + "ADSProductsInfo.xml");
         if (productInfoFile.exists()) {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setValidating(false);
            factory.setAttribute("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            Document productInfoDoc = factory.newDocumentBuilder().parse(productInfoFile);
            Element rootElement = productInfoDoc.getDocumentElement();
            NodeList nodeList = rootElement.getElementsByTagName("ADSProductInfos");

            for (int i = 0; i < nodeList.getLength(); i++) {
               Node node = nodeList.item(i);
               String installProdName = ((Element)node).getAttribute("INSTALLATION_PRODUCT_NAME").isEmpty()
                  ? ((Element)node).getAttribute("INSTALLATION_TAG_NAME")
                  : ((Element)node).getAttribute("INSTALLATION_PRODUCT_NAME");
               NamedNodeMap nodeMap = node.getAttributes();
               HashMap<String, String> currentProduct = new HashMap<>();

               for (int j = 0; j < nodeMap.getLength(); j++) {
                  Attr attribute = (Attr)nodeMap.item(j);
                  String attrName = attribute.getNodeName();
                  String attrValue = attribute.getNodeValue();
                  currentProduct.put(attrName, attrValue);
               }

               productInfos.put(installProdName, currentProduct);
            }
         }
      } catch (Exception var16) {
         logger.log(Level.INFO, " Exception while getting ProdutInfo from File :: ", (Throwable)var16);
      }

      return productInfos;
   }

   public static boolean isWindows() {
      return OSCheckUtil.isWindows(OSCheckUtil.getOS());
   }

   public static boolean isFirstTimeStartup() {
      String sName = System.getProperty("server.home") + File.separator + "lib" + File.separator + "petinfo.dat";
      String prdName = System.getProperty("server.home") + File.separator + "lib" + File.separator + "productinfo.dat";
      Indication indicationObject = Indication.getInstanceToWrite(sName, prdName);

      try {
         indicationObject.deSerialize();
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return !indicationObject.getFirstTimeUser();
   }

   public static boolean isSSLEnabled() {
      boolean isSSLEnabled = false;

      try {
         String filename = "..";
         if (System.getProperty("server.home") != null) {
            filename = System.getProperty("server.home");
         }

         filename = filename + File.separator + "conf" + File.separator + "server.xml";
         DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
         factory.setValidating(false);
         factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
         factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
         factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
         factory.setFeature("http://javax.xml.XMLConstants/feature/secure-processing", true);
         factory.setXIncludeAware(false);
         factory.setExpandEntityReferences(false);
         File portFile = new File(filename);
         Document document = factory.newDocumentBuilder().parse(portFile);
         Element root = document.getDocumentElement();
         if (root != null) {
            NodeList clist = root.getElementsByTagName("Connector");

            for (int k = 0; k < clist.getLength(); k++) {
               Node cl = clist.item(k);
               String nodeName = ((Element)cl).getAttribute("name");
               if (nodeName != null && nodeName.equalsIgnoreCase("ssl")) {
                  isSSLEnabled = true;
               }
            }
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception occurred during product starter.isSSLEnabled()", (Throwable)var10);
      }

      return isSSLEnabled;
   }
}
