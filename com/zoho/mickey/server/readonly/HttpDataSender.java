package com.zoho.mickey.server.readonly;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.zoho.clustering.util.HttpMethod;
import java.io.IOException;
import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class HttpDataSender {
   private static HttpDataSender inst = null;
   private static final Logger LOGGER = Logger.getLogger(HttpDataSender.class.getName());
   private static ROServerConfig config;
   private static String uniqueID = null;

   public static HttpDataSender getInstance() {
      if (inst == null) {
         try {
            config = ROUtil.getROConfig();
         } catch (Exception var1) {
            throw new RuntimeException("Exception occurred while initializing ROServerConfig", var1);
         }

         inst = new HttpDataSender();
      }

      return inst;
   }

   public HttpDataSender.STATUS sendData(DataMarshall data) {
      this.loadUniqueId();
      if (uniqueID == null) {
         return HttpDataSender.STATUS.UNIQUEID_NOT_LOADED;
      } else {
         String url = createURL("https", config.getPrimaryServerIP(), config.getConnectorPort(), config.getHttpdataURI());
         HttpMethod httpMeth = new HttpMethod(url);
         httpMeth.setConnectionTimeout(config.getHttpPollConnTimeout());
         httpMeth.setReadTimeout(config.getHttpPollReadTimeout());
         httpMeth.setHostnameVerifierClassName(config.getHostnameVerifierClassName());
         httpMeth.setSSLSocketFactory(config.getSslSocketFactoryClassName());
         httpMeth.setRequestMethod("POST");
         httpMeth.setPostParam("operationType=" + data.getKey() + "&value=" + data.getValue());
         httpMeth.setRequestHeader(new HashMap<String, String>() {
            {
               this.put("uniqueID", HttpDataSender.uniqueID);
               this.put("ROServer", HttpDataSender.config.getIpAddress());
            }
         });
         int httpStatus = 0;

         try {
            httpStatus = httpMeth.execute();
         } catch (IOException var6) {
            LOGGER.log(Level.WARNING, "IO ERROR. http status update URL: {0}. Exception: {1}", new Object[]{httpMeth.getURL(), var6.toString()});
            uniqueID = null;
            LOGGER.log(Level.WARNING, "httpStatus :: {0}", httpStatus);
            return HttpDataSender.STATUS.SERVER_DOWN;
         }

         if (httpStatus == 500) {
            return HttpDataSender.STATUS.UPDATE_FAILED;
         } else if (httpStatus == 400) {
            LOGGER.log(Level.WARNING, "Request is termed as Bad Request");
            return HttpDataSender.STATUS.BAD_REQUEST;
         } else if (httpStatus != 503 && httpStatus != 502 && httpStatus != 504 && httpStatus != 401) {
            if (httpStatus == 200) {
               return HttpDataSender.STATUS.UPDATED;
            } else {
               LOGGER.log(Level.WARNING, "httpStatus :: {0}", httpStatus);
               return HttpDataSender.STATUS.RETRY;
            }
         } else {
            if (httpStatus == 401) {
               uniqueID = null;
            }

            LOGGER.log(Level.WARNING, "HTTP ERROR [{0}]. http_poll request. URL: {1}", new Object[]{httpStatus, httpMeth.getURL()});
            return HttpDataSender.STATUS.SERVER_DOWN;
         }
      }
   }

   private void loadUniqueId() {
      if (uniqueID == null) {
         try {
            Criteria c = new Criteria(Column.getColumn("ROInfo", "SERVER"), config.getIpAddress(), 0);
            DataObject ro_info = DataAccess.get("ROInfo", c);
            uniqueID = ro_info.size("ROInfo") == 1 ? ro_info.getFirstRow("ROInfo").getString("SECRET") : null;
         } catch (DataAccessException var3) {
            LOGGER.log(Level.WARNING, "Exception occurred while getting uniqueID value :: ", (Throwable)var3);
         }
      }
   }

   private static String createURL(String protocol, String peerIP, String connectorPort, String uriPart) {
      boolean uriStartWithSlash = uriPart.startsWith("/");
      String urlPart = protocol + "://" + peerIP + ":" + connectorPort;
      return uriStartWithSlash ? urlPart + uriPart : urlPart + '/' + uriPart;
   }

   public static enum STATUS {
      UPDATED,
      UPDATE_FAILED,
      SERVER_DOWN,
      UNIQUEID_NOT_LOADED,
      BAD_REQUEST,
      RETRY;
   }
}
