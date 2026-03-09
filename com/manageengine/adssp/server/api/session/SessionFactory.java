package com.manageengine.adssp.server.api.session;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class SessionFactory {
   private static Logger logger = Logger.getLogger(SessionFactory.class.getName());
   private static String _SESSION_TABLE = "SSPRequestSession";

   public static String createSession(JSONObject sessionProps, Long sessionExpiryTime) {
      String token = null;

      try {
         preProcessSessionData(sessionProps);
         DataObject dataObject = DBUtil.getPersistenceLite().constructDataObject();
         Row row = new Row(_SESSION_TABLE);
         row.set("DATA", StringUtil.compress(sessionProps.toString()));
         row.set("EXPIRY_TIME", sessionExpiryTime);
         token = UUID.randomUUID().toString() + String.valueOf(System.currentTimeMillis());
         row.set("TOKEN", token);
         dataObject.addRow(row);
         DBUtil.getPersistenceLite().add(dataObject);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "SessionFactory:: createSession : Exception - ", (Throwable)var5);
      }

      return token;
   }

   public static JSONObject getSession(String reqSessionToken) {
      if (reqSessionToken != null) {
         try {
            Criteria criteria = new Criteria(Column.getColumn(_SESSION_TABLE, "TOKEN"), reqSessionToken, 0);
            DataObject dataObject = DBUtil.getDataObject(_SESSION_TABLE, criteria);
            if (!dataObject.isEmpty()) {
               Row row = dataObject.getFirstRow(_SESSION_TABLE);
               if ((Long)row.get("EXPIRY_TIME") > System.currentTimeMillis()) {
                  String decompressedString = StringUtil.decompress((String)row.get("DATA"));
                  return new JSONObject(decompressedString);
               }

               logger.log(Level.INFO, "SessionFactory:: getSession : Destroying MFA transaction " + reqSessionToken);
               DBUtil.getPersistenceLite().delete(criteria);
            }
         } catch (Exception var5) {
            logger.log(Level.SEVERE, "SessionFactory:: getSession : Exception - ", (Throwable)var5);
         }
      }

      return null;
   }

   public static void updateSession(String reqSessionToken, String key, JSONObject value) {
      try {
         JSONObject sessionObject = getSession(reqSessionToken);
         if (sessionObject != null) {
            sessionObject.put(key, value);
            preProcessSessionData(sessionObject);
            UpdateQuery updateQuery = new UpdateQueryImpl(_SESSION_TABLE);
            Criteria criteria = new Criteria(Column.getColumn(_SESSION_TABLE, "TOKEN"), reqSessionToken, 0);
            updateQuery.setCriteria(criteria);
            updateQuery.setUpdateColumn("DATA", StringUtil.compress(sessionObject.toString()));
            DBUtil.getPersistenceLite().update(updateQuery);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "SessionFactory:: updateSession : Exception - ", (Throwable)var6);
      }
   }

   public static void deleteSession(String reqSessionToken) {
      try {
         Criteria criteria = new Criteria(Column.getColumn(_SESSION_TABLE, "TOKEN"), reqSessionToken, 0);
         DBUtil.getPersistenceLite().delete(criteria);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "SessionFactory:: deleteSession : Exception - ", (Throwable)var2);
      }
   }

   public static void cleanSessionBuffer() {
      try {
         DeleteQuery deleteQuery = new DeleteQueryImpl(_SESSION_TABLE);
         Criteria criteria = new Criteria(new Column(_SESSION_TABLE, "EXPIRY_TIME"), System.currentTimeMillis(), 7);
         deleteQuery.setCriteria(criteria);
         DBUtil.getPersistenceLite().delete(deleteQuery);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "SessionFactory:: cleanSessionBuffer : Exception - ", (Throwable)var2);
      }
   }

   public static void preProcessSessionData(JSONObject sessionProps) {
      if (sessionProps.has("MFA_PROPS") && sessionProps.optJSONObject("MFA_PROPS").has("CLIENT_AUTH_CERT")) {
         sessionProps.optJSONObject("MFA_PROPS").remove("CLIENT_AUTH_CERT");
      }
   }
}
