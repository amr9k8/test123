package com.manageengine.ads.startup.util;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.ServerSocket;
import java.net.URL;
import java.net.URLConnection;
import java.security.KeyManagementException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.Properties;
import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLSession;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class ServerHandler {
   public static final String PRODUCT_SERVICE_NAME = "AD360";
   public static final int NO_PROBLEM = 0;
   public static final int PORT_OCCUPIED_BY_OTHERS = 1;
   public static final int PORT_OUT_OF_RANGE = 3;
   public static final String WEB_CONNECTOR_NAME = "WebServer";
   public static final String SSL_CONNECTOR_NAME = "SSL";
   public static final String CONNECTOR_TAG = "Connector";
   public static final String VALVE_TAG = "Valve";
   public static final String HOST_TAG = "Host";
   public static final String ALL_INTERFACE_IP = "0.0.0.0";
   static int currentCount = 0;
   static Element rootElement = null;
   static String fileName = null;

   public static void init() {
      if (rootElement == null) {
         String filePath = ".." + File.separator + "conf" + File.separator + "server.xml";
         fileName = filePath;
         parseXml(filePath);
      }
   }

   public static void resetRootElement() {
      rootElement = null;
   }

   public static int isPortUsable(String portNumber) {
      try {
         int port = Integer.parseInt(portNumber);
         if (port <= 0 || port > 65535) {
            return 3;
         } else {
            return checkPortAvailability(port) ? 0 : 1;
         }
      } catch (Exception var2) {
         return 1;
      }
   }

   public static void parseXml(String filePath) {
      try {
         fileName = filePath;
         DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
         File portFile = new File(filePath);
         Document document = factory.newDocumentBuilder().parse(portFile);
         rootElement = document.getDocumentElement();
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static String getAddress(String connectorName) {
      return getValue(connectorName, "address");
   }

   public static int getPort(String connectorName) {
      String value = getValue(connectorName, "port");
      return value != null ? Integer.parseInt(value) : -1;
   }

   public static String getContextPathName(String webServerContextFile) {
      String nodeName = null;
      if (webServerContextFile == null || webServerContextFile != null && !new File(webServerContextFile).exists()) {
         webServerContextFile = ".." + File.separator + "conf" + File.separator + "server.xml";
      }

      parseXml(webServerContextFile);
      NodeList nlist = rootElement.getElementsByTagName("Service");

      for (int j = 0; j < nlist.getLength(); j++) {
         Node nl = nlist.item(j);
         NodeList clist = ((Element)nl).getElementsByTagName("Context");
         Node cl = clist.item(0);
         nodeName = ((Element)cl).getAttribute("path");
      }

      return nodeName;
   }

   public static String getValue(String connectorName, String attributeName) {
      if (rootElement == null) {
         return null;
      } else {
         NodeList nlist = rootElement.getElementsByTagName("Service");

         for (int j = 0; j < nlist.getLength(); j++) {
            Node nl = nlist.item(j);
            NodeList clist = ((Element)nl).getElementsByTagName("Connector");

            for (int k = 0; k < clist.getLength(); k++) {
               Node cl = clist.item(k);
               String nodeName = ((Element)cl).getAttribute("name");
               if (nodeName != null && nodeName.equalsIgnoreCase(connectorName)) {
                  return ((Element)cl).getAttribute(attributeName);
               }
            }
         }

         return null;
      }
   }

   public static Properties getAllValues(String tagType, String attributeName, String attributeValue) {
      Properties result = new Properties();
      init();
      NodeList nlist = rootElement.getElementsByTagName("Service");

      for (int j = 0; j < nlist.getLength(); j++) {
         Node nl = nlist.item(j);
         NodeList clist = ((Element)nl).getElementsByTagName(tagType);

         for (int k = 0; k < clist.getLength(); k++) {
            Node cl = clist.item(k);
            String nodeName = ((Element)cl).getAttribute(attributeName);
            if (nodeName != null && nodeName.equalsIgnoreCase(attributeValue)) {
               NamedNodeMap nodeMap = cl.getAttributes();

               for (int i = 0; i < nodeMap.getLength(); i++) {
                  result.put(nodeMap.item(i).getNodeName(), nodeMap.item(i).getNodeValue());
               }
            }
         }
      }

      return result;
   }

   public static boolean changePort(Properties p) {
      boolean result = false;
      NodeList nlist = rootElement.getElementsByTagName("Service");

      for (int j = 0; j < nlist.getLength(); j++) {
         Node nl = nlist.item(j);
         NodeList clist = ((Element)nl).getElementsByTagName("Connector");

         for (int k = 0; k < clist.getLength(); k++) {
            Node cl = clist.item(k);
            String nodeName = ((Element)cl).getAttribute("name");
            if (p.getProperty(nodeName) != null) {
               String portValue = ((Element)cl).getAttribute("port");
               String newWebPort = p.getProperty(nodeName);
               if (newWebPort != null) {
                  ((Element)cl).setAttribute("port", newWebPort);
                  if (p.getProperty("address") != null) {
                     ((Element)cl).setAttribute("address", p.getProperty("address"));
                  }

                  if (nodeName.equalsIgnoreCase("WebServer")) {
                     String sslWebPort = p.getProperty("SSL");
                     if (sslWebPort != null) {
                        ((Element)cl).setAttribute("redirectPort", sslWebPort);
                     }
                  }

                  result = true;
               }
            }
         }
      }

      if (result) {
         writeToFile();
      }

      return result;
   }

   public static Properties updateServerConfig(Properties props) throws Exception {
      try {
         int portUsable = isPortUsable(props.getProperty("WebServer"));
         boolean portException = false;
         if (portUsable != 0) {
            props.put("HTTP", portUsable);
            portException = true;
         }

         if (props.containsKey("SSL")) {
            portUsable = isPortUsable(props.getProperty("SSL"));
            if (portUsable != 0) {
               props.put("HTTPS", portUsable);
               portException = true;
            }
         }

         if (!portException) {
            createPortCheckUtil();
            changePort(props);
         }

         return props;
      } catch (Exception var3) {
         throw var3;
      }
   }

   public static boolean checkPortAvailability(int portNum) {
      if (portNum < 0) {
         return false;
      } else {
         try {
            ServerSocket sock = new ServerSocket(portNum);
            sock.close();
            return true;
         } catch (Exception var2) {
            return false;
         }
      }
   }

   private static void writeToFile() {
      try {
         TransformerFactory fac = TransformerFactory.newInstance();
         Transformer trans = fac.newTransformer();
         trans.setOutputProperty("indent", "yes");
         DOMSource domSource = new DOMSource(rootElement);
         FileWriter writer = new FileWriter(new File(fileName));
         StreamResult streamResult = new StreamResult(writer);
         trans.transform(domSource, streamResult);
         if (writer != null) {
            writer.flush();
            writer.close();
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static String getWebServerAddress(String webServerPortFile) {
      if (webServerPortFile == null || webServerPortFile != null && !new File(webServerPortFile).exists()) {
         webServerPortFile = ".." + File.separator + "conf" + File.separator + "server.xml";
      }

      parseXml(webServerPortFile);
      String address = getAddress("WebServer");
      if (address != null && address.equals("0.0.0.0")) {
         address = "";
      }

      return address;
   }

   public static int getWebServerPort(String webServerPortFile) {
      if (webServerPortFile == null || webServerPortFile != null && !new File(webServerPortFile).exists()) {
         webServerPortFile = ".." + File.separator + "conf" + File.separator + "server.xml";
      }

      parseXml(webServerPortFile);
      return getPort(StartupUtil.isSSLEnabled() ? "SSL" : "WebServer");
   }

   public static int getWebServerPort() {
      if (rootElement == null) {
         String webServerPortFile = ".." + File.separator + "conf" + File.separator + "server.xml";
         parseXml(webServerPortFile);
      }

      return getPort("WebServer");
   }

   public static int getSSLPort() {
      if (rootElement == null) {
         String webServerPortFile = ".." + File.separator + "conf" + File.separator + "server.xml";
         parseXml(webServerPortFile);
      }

      return getPort("SSL");
   }

   public static int changeWebServerPort(int portno) throws Exception {
      int portUsable = isPortUsable(String.valueOf(portno));

      try {
         if (portUsable == 0) {
            int sslPort = getSSLPortForWebServerPort(portno);
            Properties props = new Properties();
            props.setProperty("WebServer", String.valueOf(portno));
            createPortCheckUtil();
            boolean result = changePort(props);
            return 0;
         } else {
            return portUsable;
         }
      } catch (Exception var5) {
         throw var5;
      }
   }

   public static int changeSSLPort(int portno) throws Exception {
      int portUsable = isPortUsable(String.valueOf(portno));

      try {
         if (portUsable == 0) {
            Properties props = new Properties();
            props.setProperty("WebServer", String.valueOf(getWebServerPort()));
            props.setProperty("SSL", String.valueOf(portno));
            createPortCheckUtil();
            boolean result = changePort(props);
            return 0;
         } else {
            return portUsable;
         }
      } catch (Exception var4) {
         throw var4;
      }
   }

   public static int getSSLPortForWebServerPort(int port) {
      int diffVal = 363;
      return port + diffVal;
   }

   public static boolean isServerAlreadyRunning(String url) {
      return testConnection(url);
   }

   public static boolean isServerRunning(String url) {
      return testConnection(url);
   }

   public static URLConnection openADSURLConnection(String url) throws Exception {
      URL connectionURL = new URL(url);
      URLConnection urlConnection = connectionURL.openConnection();
      urlConnection.setDoOutput(true);
      urlConnection.setDoInput(true);
      urlConnection.setUseCaches(false);
      urlConnection.setReadTimeout(60000);
      urlConnection.setConnectTimeout(10000);
      urlConnection.setRequestProperty("Connection", "close");
      setSSLValidationConfig((HttpURLConnection)urlConnection);
      return urlConnection;
   }

   private static void setSSLValidationConfig(HttpURLConnection urlConnection) throws NoSuchAlgorithmException, KeyManagementException {
      Properties serviceProps = StartupUtil.getProperties(".." + File.separator + "conf" + File.separator + "service.properties");
      if (urlConnection instanceof HttpsURLConnection && Boolean.parseBoolean(serviceProps.getProperty("startup.urlconnection.disable_ssl_validation", "true"))
         )
       {
         HttpsURLConnection httpsURLConnection = (HttpsURLConnection)urlConnection;
         SSLContext sc = SSLContext.getInstance("SSL");
         HostnameVerifier hostVerifier = new HostnameVerifier() {
            @Override
            public boolean verify(String urlHostName, SSLSession session) {
               return true;
            }
         };
         sc.init(null, getADSTrustManager(), new SecureRandom());
         httpsURLConnection.setSSLSocketFactory(sc.getSocketFactory());
         httpsURLConnection.setHostnameVerifier(hostVerifier);
      }
   }

   private static TrustManager[] getADSTrustManager() {
      return new TrustManager[]{new X509TrustManager() {
         @Override
         public X509Certificate[] getAcceptedIssuers() {
            return null;
         }

         @Override
         public void checkClientTrusted(X509Certificate[] certs, String authType) {
         }

         @Override
         public void checkServerTrusted(X509Certificate[] certs, String authType) {
         }
      }};
   }

   public static boolean testConnection(String urlString) {
      try {
         URLConnection connection = openADSURLConnection(urlString);
         connection.getInputStream();
         return true;
      } catch (SSLHandshakeException var2) {
         return true;
      } catch (IOException var3) {
         if (var3.getMessage() != null
            && (
               var3.getMessage().contains("HTTPS hostname wrong")
                  || var3.getMessage().contains("Server redirected too many")
                  || var3.getMessage().contains("Error writing to server")
            )) {
            return true;
         }
      } catch (Exception var4) {
         if (var4.getMessage().contains("Server redirected too many") || var4.getMessage().contains("Authentication failure")) {
            return true;
         }
      }

      return false;
   }

   private static void createPortCheckUtil() {
      if (rootElement == null) {
         String webServerPortFile = ".." + File.separator + "conf" + File.separator + "server.xml";
         parseXml(webServerPortFile);
      }
   }

   public static void updateValues(String tagType, String attributeName, String attributeValue, Properties attributeValues) {
      init();
      Element elementToUpdate = null;
      NodeList nlist = rootElement.getElementsByTagName("Service");

      for (int j = 0; j < nlist.getLength(); j++) {
         Node nl = nlist.item(j);
         NodeList clist = ((Element)nl).getElementsByTagName(tagType);

         for (int k = 0; k < clist.getLength(); k++) {
            Node cl = clist.item(k);
            String nodeName = ((Element)cl).getAttribute(attributeName);
            if (nodeName != null && nodeName.equalsIgnoreCase(attributeValue)) {
               elementToUpdate = (Element)cl;
            }
         }
      }

      if (elementToUpdate != null) {
         for (String attributeKey : attributeValues.keySet()) {
            elementToUpdate.setAttribute(attributeKey, attributeValues.getProperty(attributeKey));
         }

         writeToFile();
      } else {
         elementToUpdate = rootElement.getOwnerDocument().createElement(tagType);
         Node hostNode = rootElement.getElementsByTagName("Host").item(0);

         for (String attributeKey : attributeValues.keySet()) {
            elementToUpdate.setAttribute(attributeKey, attributeValues.getProperty(attributeKey));
         }

         hostNode.appendChild(elementToUpdate);
         writeToFile();
      }
   }

   public static void remove(String tagType, String attributeName, String attributeValue) {
      init();
      Element elementToRemove = null;
      NodeList nlist = rootElement.getElementsByTagName("Service");

      for (int j = 0; j < nlist.getLength(); j++) {
         Node nl = nlist.item(j);
         NodeList clist = ((Element)nl).getElementsByTagName(tagType);

         for (int k = 0; k < clist.getLength(); k++) {
            Node cl = clist.item(k);
            String nodeName = ((Element)cl).getAttribute(attributeName);
            if (nodeName != null && nodeName.equalsIgnoreCase(attributeValue)) {
               elementToRemove = (Element)cl;
            }
         }
      }

      if (elementToRemove != null) {
         elementToRemove.getParentNode().removeChild(elementToRemove);
         writeToFile();
      }
   }
}
