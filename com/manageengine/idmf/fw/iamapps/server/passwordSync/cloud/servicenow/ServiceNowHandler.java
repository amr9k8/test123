package com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.servicenow;

import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.IDMBasePasswordSyncAppImpl;
import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.NoRouteToHostException;
import java.net.URL;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.io.IOUtils;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

public class ServiceNowHandler extends IDMBasePasswordSyncAppImpl {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   static JSONObject QUERY_PARAMS;
   static String[] SYSPARM_FIELDS = new String[]{"sys_id", "user_password", "locked_out"};
   static String DEFAULT_DOMAIN_SUFFIX = ".service-now.com";
   static boolean SYSPARM_INPUT_DISPLAY_VALUE = true;
   String errorstat = "config";
   String id;
   String lockout_flag;
   String url;
   JSONObject status = new JSONObject();
   HttpURLConnection urlConnection;

   public String getServiceNowURL(String domain) {
      if (!domain.contains(DEFAULT_DOMAIN_SUFFIX)) {
         domain = domain + DEFAULT_DOMAIN_SUFFIX;
      }

      return "https://" + domain + "/api/now/table/sys_user";
   }

   public void passwordOps(JSONObject details) throws Exception {
      DataOutputStream wr = null;

      try {
         if (this.authenticate(details)) {
            this.status = new JSONObject();
            String username = (String)details.get("USER_NAME");
            String adminpass = (String)details.get("PASSWORD");
            String enduser = (String)details.get("END_USER_NAME");
            String password = (String)details.get("NEW_PASSWORD");
            String domain = (String)details.get("DOMAIN_NAME");
            String userpass = username + ":" + adminpass;
            JSONObject data = new JSONObject();
            String authencode = "Basic " + new String(Base64.encodeBase64(userpass.getBytes()));
            data.put("user_password", password);
            this.urlConnection = (HttpURLConnection)new URL(
                  this.getServiceNowURL(domain)
                     + "/"
                     + this.id
                     + "?"
                     + QUERY_PARAMS.optString("sysparm_fields", null)
                     + "&"
                     + QUERY_PARAMS.optString("sysparm_input_display_value", null)
               )
               .openConnection();
            this.urlConnection.setRequestProperty("X-HTTP-Method-Override", "PATCH");
            this.urlConnection.setRequestMethod("POST");
            this.urlConnection.setRequestProperty("Content-Type", "application/json");
            this.urlConnection.setRequestProperty("charset", "utf-8");
            this.urlConnection.setRequestProperty("Authorization", authencode);
            this.urlConnection.setDoOutput(true);
            wr = new DataOutputStream(this.urlConnection.getOutputStream());
            wr.writeBytes(data.toString());
            wr.flush();
            BufferedReader in = new BufferedReader(new InputStreamReader(this.urlConnection.getInputStream()));
            String responseBody = in.readLine();
            in.close();
            this.status.put("sSTATUS", "idm.nonad.pwdsync.servicenow." + this.errorstat + "_success");
         }
      } catch (Exception var16) {
         if (this.status.has("eSTATUS")) {
            if (this.status.optString("eSTATUS", null).contains("INVALID_USER_OR_PASS")) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.servicenow." + this.errorstat + "_invalid_admin_password");
            }
         } else {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.servicenow." + this.errorstat + "_internal_error");
         }

         logger.log(Level.INFO, "Problem while connecting servicenow. [{0}]", var16.getMessage());
      } finally {
         if (wr != null) {
            wr.close();
         }
      }
   }

   @Override
   public boolean connectAccount(JSONObject details) throws Exception {
      this.errorstat = "config";

      try {
         String username = (String)details.get("USER_NAME");
         String password = (String)details.get("PASSWORD");
         String domain = (String)details.get("DOMAIN_NAME");
         String userpass = username + ":" + password;
         String authencode = "Basic " + new String(Base64.encodeBase64(userpass.getBytes()));
         String sysparamQuery = "user_name";
         this.setProxySettings();
         String query_username = URLEncoder.encode(username, "UTF-8");
         this.urlConnection = (HttpURLConnection)new URL(
               this.getServiceNowURL(domain) + "?sysparm_query=" + sysparamQuery + "=" + query_username + "&" + QUERY_PARAMS.optString("sysparm_fields", null)
            )
            .openConnection();
         this.urlConnection.setRequestMethod("GET");
         this.urlConnection.setRequestProperty("Authorization", authencode);
         int response_code = this.urlConnection.getResponseCode();
         if (response_code == 401) {
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00007"));
         } else if (response_code == 200) {
            BufferedReader in = new BufferedReader(new InputStreamReader(this.urlConnection.getInputStream()));
            String responseBody = IOUtils.toString(in);
            logger.log(Level.FINE, "ServiceNow Response body :: ", responseBody);
            JSONObject response = (JSONObject)new JSONTokener(responseBody).nextValue();
            if (response.has("result")) {
               var result = (JSONArray & JSONArray)response.get("result");
               if (result.length() == 0) {
                  this.status.put("eSTATUS", "idm.nonad.pwdsync.servicenow.username_not_found");
                  return false;
               }

               return true;
            }

            if (response.has("error")) {
               logger.log(Level.INFO, "Service Now Error Response. {0}", response.toString());
               this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00007"));
            }
         }
      } catch (UnknownHostException var14) {
         logger.log(Level.INFO, "Connection Error in Service Now. {0}", var14.getMessage());
         this.status.put("eSTATUS", "idm.nonad.pwdsync.servicenow." + this.errorstat + "_connection_error");
      } catch (NoRouteToHostException var15) {
         logger.log(Level.INFO, "Connection Error(Route) in Service Now. [{0}]", var15.getMessage());
         this.status.put("eSTATUS", "idm.nonad.pwdsync.servicenow." + this.errorstat + "_connection_error");
      } catch (Exception var16) {
         logger.log(Level.INFO, "Error in Service Now. [{0}]", var16.getMessage());
         this.status.put("eSTATUS", "idm.nonad.pwdsync.servicenow." + this.errorstat + "_internal_error");
         if (var16.getMessage().equalsIgnoreCase("INVALID_PROXY_SETTINGS")) {
            this.status.put("eSTATUS", "idm.iamapps.pwdsync.error.proxy_error_message");
         }
      }

      throw new Exception((String)this.status.get("eSTATUS"));
   }

   @Override
   public boolean authenticate(JSONObject details) throws Exception {
      try {
         String username = (String)details.get("USER_NAME");
         String adminpass = (String)details.get("PASSWORD");
         String domain = (String)details.get("DOMAIN_NAME");
         String query_username = username;
         String userpass = username + ":" + adminpass;
         String authencode = "Basic " + new String(Base64.encodeBase64(userpass.getBytes()));
         String sysparamQuery = "user_name";
         this.setProxySettings();
         if (details.has("END_USER_NAME")) {
            query_username = (String)details.get("END_USER_NAME");
            sysparamQuery = (String)details.get("MAPPED_APP_ATTRIBUTE");
            logger.log(Level.INFO, "Mapped attribute in the service now is {0}", sysparamQuery);
         }

         query_username = URLEncoder.encode(query_username, "UTF-8");
         this.urlConnection = (HttpURLConnection)new URL(
               this.getServiceNowURL(domain) + "?sysparm_query=" + sysparamQuery + "=" + query_username + "&" + QUERY_PARAMS.optString("sysparm_fields", null)
            )
            .openConnection();
         this.urlConnection.setRequestMethod("GET");
         this.urlConnection.setRequestProperty("Authorization", authencode);
         int response_code = this.urlConnection.getResponseCode();
         if (response_code == 401) {
            this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00007"));
         } else if (response_code == 200) {
            BufferedReader in = new BufferedReader(new InputStreamReader(this.urlConnection.getInputStream()));
            String responseBody = IOUtils.toString(in);
            logger.log(Level.FINE, "ServiceNow Response body :: ", responseBody);
            JSONObject response = (JSONObject)new JSONTokener(responseBody).nextValue();
            if (response.has("result")) {
               var result = (JSONArray & JSONArray)response.get("result");
               if (result.length() == 0) {
                  this.status.put("eSTATUS", "idm.nonad.pwdsync.servicenow.username_not_found");
                  return false;
               }

               if (result.length() > 1) {
                  this.status.put("eSTATUS", "idm.nonad.pwdsync.servicenow.multiple_accounts_matched");
                  return false;
               }

               this.id = (String)((JSONObject)result.get(0)).get("sys_id");
               if (((JSONObject)result.get(0)).has("user_password") && ((JSONObject)result.get(0)).has("locked_out")) {
                  this.lockout_flag = (String)((JSONObject)result.get(0)).get("locked_out");
                  this.status.put("sSTATUS", "idm.nonad.pwdsync.servicenow.config_all");
                  return true;
               }

               if (((JSONObject)result.get(0)).has("user_password")) {
                  if (!this.errorstat.contains("lockout")) {
                     this.status.put("eSTATUS", "idm.nonad.pwdsync.servicenow.config_password_sync");
                     return true;
                  }

                  this.status.put("eSTATUS", "idm.nonad.pwdsync.servicenow.unauthorized_" + this.errorstat);
               } else if (((JSONObject)result.get(0)).has("locked_out")) {
                  this.lockout_flag = (String)((JSONObject)result.get(0)).get("locked_out");
                  if (!this.errorstat.contains("password")) {
                     this.status.put("eSTATUS", "idm.nonad.pwdsync.servicenow.config_account_unlock");
                     return true;
                  }

                  this.status.put("eSTATUS", "idm.nonad.pwdsync.servicenow.unauthorized_" + this.errorstat);
               } else {
                  this.status.put("eSTATUS", "idm.nonad.pwdsync.servicenow.user_unauthorized");
               }
            } else if (response.has("error")) {
               logger.log(Level.INFO, "Service Now Error Response. {0}", response.toString());
               this.status.put("eSTATUS", ADSErrorHandler.getFormattedError("00007"));
            }
         }
      } catch (UnknownHostException var14) {
         logger.log(Level.INFO, "Connection Error in Service Now. {0}", var14.getMessage());
         this.status.put("eSTATUS", "idm.nonad.pwdsync.servicenow." + this.errorstat + "_connection_error");
      } catch (NoRouteToHostException var15) {
         logger.log(Level.INFO, "Connection Error(Route) in Service Now. [{0}]", var15.getMessage());
         this.status.put("eSTATUS", "idm.nonad.pwdsync.servicenow." + this.errorstat + "_connection_error");
      } catch (Exception var16) {
         logger.log(Level.INFO, "Error in Service Now. [{0}]", var16.getMessage());
         this.status.put("eSTATUS", "idm.nonad.pwdsync.servicenow." + this.errorstat + "_internal_error");
         if (var16.getMessage().equalsIgnoreCase("INVALID_PROXY_SETTINGS")) {
            this.status.put("eSTATUS", "idm.iamapps.pwdsync.error.proxy_error_message");
         }
      }

      throw new Exception((String)this.status.get("eSTATUS"));
   }

   @Override
   public void changePassword(JSONObject details) throws Exception {
      this.errorstat = "password_change";
      this.passwordOps(details);
   }

   @Override
   public void resetPassword(JSONObject details) throws Exception {
      this.errorstat = "password_reset";
      this.passwordOps(details);
   }

   @Override
   public void unlockUser(JSONObject details) throws Exception {
      DataOutputStream wr = null;

      try {
         this.errorstat = "lockout";
         if (this.authenticate(details)) {
            this.status = new JSONObject();
            if (this.lockout_flag.equals("true")) {
               String username = (String)details.get("USER_NAME");
               String adminpass = (String)details.get("PASSWORD");
               String enduser = (String)details.get("END_USER_NAME");
               String domain = (String)details.get("DOMAIN_NAME");
               String userpass = username + ":" + adminpass;
               JSONObject data = new JSONObject();
               String authencode = "Basic " + new String(Base64.encodeBase64(userpass.getBytes()));
               data.put("locked_out", "false");
               this.urlConnection = (HttpURLConnection)new URL(
                     this.getServiceNowURL(domain)
                        + "/"
                        + this.id
                        + "?"
                        + QUERY_PARAMS.optString("sysparm_fields", null)
                        + "&"
                        + QUERY_PARAMS.optString("sysparm_input_display_value", null)
                  )
                  .openConnection();
               this.urlConnection.setRequestProperty("X-HTTP-Method-Override", "PATCH");
               this.urlConnection.setRequestMethod("POST");
               this.urlConnection.setRequestProperty("Content-Type", "application/json");
               this.urlConnection.setRequestProperty("charset", "utf-8");
               this.urlConnection.setRequestProperty("Authorization", authencode);
               this.urlConnection.setDoOutput(true);
               wr = new DataOutputStream(this.urlConnection.getOutputStream());
               wr.writeBytes(data.toString());
               wr.flush();
               BufferedReader in = new BufferedReader(new InputStreamReader(this.urlConnection.getInputStream()));
               String responseBody = in.readLine();
               in.close();
               this.status.put("sSTATUS", "idm.nonad.pwdsync.servicenow.lockout_success");
            } else {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.servicenow.lockout_off");
            }
         }
      } catch (Exception var15) {
         if (this.status.has("eSTATUS")) {
            if (this.status.optString("eSTATUS", null).contains("INVALID_USER_OR_PASS")) {
               this.status.put("eSTATUS", "idm.nonad.pwdsync.servicenow." + this.errorstat + "_invalid_admin_password");
            }
         } else {
            this.status.put("eSTATUS", "idm.nonad.pwdsync.servicenow." + this.errorstat + "_internal_error");
         }

         logger.log(Level.INFO, "Problem while unlocking account in servicenow. [{0}]", var15.getMessage());
      } finally {
         if (wr != null) {
            wr.close();
         }
      }
   }

   public JSONObject getStatus() {
      try {
         if (this.status.has("eSTATUS")) {
            this.status.put("DISPLAY_MESSAGE", this.status.get("eSTATUS"));
         } else if (this.status.has("sSTATUS")) {
            this.status.put("DISPLAY_MESSAGE", this.status.get("sSTATUS"));
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var2);
      }

      return this.status;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getStatus() {
      return this.getStatus();
   }

   static {
      try {
         String fields = new String();
         QUERY_PARAMS = new JSONObject();
         QUERY_PARAMS.put("sysparm_input_display_value", "sysparm_input_display_value=" + SYSPARM_INPUT_DISPLAY_VALUE);

         for (String s : SYSPARM_FIELDS) {
            fields = fields + s + ",";
         }

         QUERY_PARAMS.put("sysparm_fields", "sysparm_fields=" + fields);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var5);
      }
   }
}
