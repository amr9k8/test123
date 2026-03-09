package com.zoho.tools.util;

import java.io.BufferedOutputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URL;
import java.net.Proxy.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.bind.DatatypeConverter;

public class NetworkUtil {
   private static final Logger LOGGER = Logger.getLogger(NetworkUtil.class.getName());

   public static ProxyProperties getProxy() {
      ProxyProperties proxy = null;

      try {
         proxy = ProxyProperties.read();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting proxy..", (Throwable)var2);
      }

      return proxy;
   }

   public static ProxyProperties getProxy(String hostAddress, String port, String userName, String password) {
      if (hostAddress != null
         && !hostAddress.trim().isEmpty()
         && port != null
         && !port.trim().isEmpty()
         && userName != null
         && !userName.trim().isEmpty()
         && password != null
         && !password.trim().isEmpty()) {
         ProxyProperties props = new ProxyProperties();
         props.setProxyAddress(hostAddress);
         props.setProxyPort(port);
         props.setProxyPass(password);
         props.setProxyUserName(userName);
         return props;
      } else {
         throw new NullPointerException("Proxy HostAddress or proxy port or proxy username or proxy password should not be null/empty.");
      }
   }

   private static String getAuth(String userName, String password) {
      if (userName != null && !userName.trim().isEmpty() && password != null && !password.trim().isEmpty()) {
         String auth = userName + ":" + password;
         return "Basic " + DatatypeConverter.printBase64Binary(auth.getBytes(StandardCharsets.UTF_8));
      } else {
         return "";
      }
   }

   public static boolean urlReachable(String urlString, ProxyProperties props) {
      HttpURLConnection huc = null;

      boolean uhe;
      try {
         huc = getConnection(urlString, props);
         if (huc != null) {
            huc.connect();
            return huc.getResponseCode() == 200;
         }

         uhe = false;
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occurred while checking url reachability.", (Throwable)var8);
         return false;
      } finally {
         if (huc != null) {
            huc.disconnect();
         }
      }

      return uhe;
   }

   public static HttpURLConnection getConnection(String address, ProxyProperties props) throws Exception {
      URL url = new URL(address);
      Proxy proxy = null;
      HttpURLConnection conn = null;
      String tunnelingProperty = null;
      String tunnelingPropertyKey = "jdk.http.auth.tunneling.disabledSchemes";
      String auth = "";
      boolean isPropertyPresent = false;

      try {
         if (props != null) {
            if (System.getProperties().contains(tunnelingPropertyKey)) {
               tunnelingProperty = System.getProperty(tunnelingPropertyKey);
               isPropertyPresent = true;
            }

            System.setProperty(tunnelingPropertyKey, "");
            proxy = new Proxy(Type.HTTP, new InetSocketAddress(props.getProxyAddress(), Integer.parseInt(props.getProxyPort())));
            auth = getAuth(props.getProxyUserName(), props.getProxyPass());
         }

         conn = (HttpURLConnection)url.openConnection(proxy == null ? Proxy.NO_PROXY : proxy);
         if (!auth.isEmpty()) {
            conn.setRequestProperty("Connection", "close");
            conn.setRequestProperty("Authorization", auth);
         }

         conn.setConnectTimeout(Integer.parseInt(System.getProperty("network.timeout", "5")) * 1000);
      } finally {
         if (isPropertyPresent) {
            System.setProperty(tunnelingPropertyKey, tunnelingProperty);
         } else if (props != null) {
            System.getProperties().remove(tunnelingPropertyKey);
         }
      }

      return conn;
   }

   public static void downloadFile(String downloadFilePath, HttpURLConnection conn) throws Exception {
      try (
         BufferedOutputStream output = new BufferedOutputStream(new FileOutputStream(Paths.get(downloadFilePath).toFile()));
         InputStream in = conn.getInputStream();
      ) {
         byte[] buffer = new byte[1024];
         long numWritten = 0L;

         int numRead;
         while ((numRead = in.read(buffer)) != -1) {
            output.write(buffer, 0, numRead);
            numWritten += numRead;
         }

         LOGGER.log(Level.INFO, "Downloaded {0} of size {1} bytes.", new Object[]{downloadFilePath, numWritten});
      }
   }
}
