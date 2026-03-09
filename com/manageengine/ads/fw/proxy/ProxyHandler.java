package com.manageengine.ads.fw.proxy;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import java.net.Authenticator;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.PasswordAuthentication;
import java.net.Proxy;
import java.net.SocketAddress;
import java.net.URL;
import java.net.Proxy.Type;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;
import sun.net.www.protocol.http.AuthCacheImpl;
import sun.net.www.protocol.http.AuthCacheValue;

public class ProxyHandler {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static final int CONNECT_TIMEOUT = 20000;

   public static void testConnection(JSONObject proxyServerProp) throws Exception {
      int status = 0;

      try {
         String proxyHost = proxyServerProp.optString("SERVER_NAME", null);
         String mailPort = proxyServerProp.optString("PORT", null);
         final String mailAuthenUser = proxyServerProp.optString("USER_NAME", null);
         final String mailAuthenPwd = proxyServerProp.optString("PASSWORD", null);
         int proxyPort = Integer.parseInt(mailPort);
         SocketAddress addr = new InetSocketAddress(proxyHost, proxyPort);
         Proxy httpProxy = new Proxy(Type.HTTP, addr);
         HttpURLConnection urlConn = null;
         URL url = new URL("http://www.manageengine.com");
         urlConn = (HttpURLConnection)url.openConnection(httpProxy);
         AuthCacheValue.setAuthCache(new AuthCacheImpl());
         if (mailAuthenUser != null && !mailAuthenUser.equals("")) {
            Authenticator.setDefault(new Authenticator() {
               @Override
               protected PasswordAuthentication getPasswordAuthentication() {
                  return new PasswordAuthentication(mailAuthenUser, mailAuthenPwd.toCharArray());
               }
            });
         }

         urlConn.setConnectTimeout(20000);
         urlConn.connect();
         int responseCode = urlConn.getResponseCode();
         if (responseCode == 407) {
            if (mailAuthenUser != null && !mailAuthenUser.isEmpty()) {
               throw new IllegalArgumentException("Error 407 : Access Denied");
            }

            throw new IllegalArgumentException();
         }
      } finally {
         Authenticator.setDefault(null);
      }
   }

   public static JSONObject getProxySettings() {
      return com.manageengine.ads.fw.common.proxy.ProxyHandler.getProxySettings();
   }

   public static void setProxySettings(HttpServletRequest request) {
      try {
         JSONObject proxySettings = new JSONObject();
         proxySettings.put("SERVER_NAME", request.getParameter("SERVER_NAME"));
         proxySettings.put("PORT", request.getParameter("PORT"));
         proxySettings.put("USER_NAME", request.getParameter("USER_NAME"));
         proxySettings.put("PASSWORD", request.getParameter("PASSWORD"));
         setProxySettings(proxySettings);
      } catch (Exception var2) {
         out.log(Level.INFO, " ", (Throwable)var2);
      }
   }

   public static void setProxySettings(JSONObject proxySettings, boolean... flags) {
      try {
         if (proxySettings.optString("SERVER_NAME").equals("")) {
            Criteria c = new Criteria(Column.getColumn("ADSProxySettings", "UNIQUE_ID"), null, 1);
            CommonUtil.getPersistence(flags).delete(c);
         } else {
            DataObject dO = CommonUtil.getPersistence(flags).get("ADSProxySettings", (Criteria)null);
            Row row = !dO.isEmpty() ? dO.getFirstRow("ADSProxySettings") : new Row("ADSProxySettings");

            for (String col : row.getColumns()) {
               if (proxySettings.has(col)) {
                  if (!proxySettings.optString(col).equals("null") && !proxySettings.optString(col).equals("")) {
                     row.set(col, MetaDataUtil.convert(proxySettings.optString(col, null), row.getColumnType(col)));
                  } else {
                     row.set(col, null);
                  }
               }
            }

            if (!dO.isEmpty()) {
               dO.updateRow(row);
               CommonUtil.getPersistence(flags).update(dO);
            } else {
               dO.addRow(row);
               CommonUtil.getPersistence(flags).add(dO);
            }
         }
      } catch (Exception var7) {
         out.log(Level.INFO, " ", (Throwable)var7);
      }
   }
}
