package com.manageengine.idmf.fw.user;

import com.manageengine.idmf.fw.api.IDMAPIFactory;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IDMManageUserHandler {
   private static Logger logger = Logger.getLogger(IDMManageUserHandler.class.getName());
   private static IDMUserInterface userImpl = IDMAPIFactory.getUserImpl();

   public static JSONObject addUsers(JSONObject request) {
      JSONObject response = null;

      try {
         response = userImpl.addUsers(request);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var3);
      }

      return response;
   }

   public static JSONObject updateUser(JSONObject data) {
      JSONObject response = null;

      try {
         response = userImpl.updateUser(data);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var3);
      }

      return response;
   }

   public static JSONObject deleteUser(JSONObject data) {
      JSONObject response = null;

      try {
         response = userImpl.deleteUser(data.getLong("id"));
      } catch (Exception var3) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var3);
      }

      return response;
   }

   public static JSONObject getUsers(JSONObject request) {
      JSONObject response = null;

      try {
         response = userImpl.getUsers(request);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, " Exception :: ", (Throwable)var3);
      }

      return response;
   }
}
