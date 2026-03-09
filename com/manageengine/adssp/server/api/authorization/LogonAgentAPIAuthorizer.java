package com.manageengine.adssp.server.api.authorization;

import com.manageengine.ads.fw.api.RestAPIAuthorization;
import com.manageengine.ads.fw.common.api.RestAPIErrorHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentAPIHandler;
import com.manageengine.adssp.server.configuration.logonagent.util.LogonAgentUtils;
import com.manageengine.adssp.server.configuration.mfa.endpoint.OfflineMFAHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.security.SecurityHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.Properties;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.codec.binary.Base64;

public class LogonAgentAPIAuthorizer implements RestAPIAuthorization, RestAPIErrorHandler {
   private static Logger logger = Logger.getLogger(LogonAgentAPIAuthorizer.class.getName());
   private static ArrayList<String> allowedAPIUrls = new ArrayList<String>() {
      {
         this.add("/RestAPI/logonagent/getAccessKey");
         this.add("/RestAPI/logonagent/mfa/addOfflineEnrollment");
         this.add("/RestAPI/logonagent/mfa/getOfflineEnrollment");
         this.add("/RestAPI/logonagent/mfa/loadwebclient");
         this.add("/RestAPI/logonagent/mfa/preauth");
         this.add("/RestAPI/logonagent/ppe/getDictDetails");
         this.add("/RestAPI/logonagent/ppe/getPublicKey");
         this.add("/RestAPI/logonagent/ppe/getPwdPolicy");
         this.add("/RestAPI/logonagent/ppe/validatePPE");
         this.add("/RestAPI/logonagent/updateStatus");
         this.add("/jsp/AgentPasswordSelfservice.jsp");
      }
   };

   public boolean isAuthorized(final HttpServletRequest request) throws Exception {
      try {
         String[] apiAuthCreds = getBasicAuthorization(request).split(":");
         if (apiAuthCreds != null && apiAuthCreds.length == 2) {
            final String agentId = apiAuthCreds[0];
            String authHash = apiAuthCreds[1];
            String authHashData = getAuthHashData(request);
            if (StringUtil.isEmpty(agentId)) {
               logger.log(Level.WARNING, "LogonAgentAPIAuthorizer :: isAuthorized : Permission denied since agentId is null");
               throw new Exception("INVALID_AUTH_REQUEST_DATA");
            } else {
               String requestURI = CommonUtil.getRelativeRequestURI(request);
               String secretKey;
               if ("/RestAPI/logonagent/getAccessKey".equalsIgnoreCase(requestURI)) {
                  secretKey = LogonAgentUtils.getInstallationKey(agentId, false);
               } else {
                  secretKey = LogonAgentUtils.getAccessKey(agentId);
                  if (StringUtil.isEmpty(secretKey)
                     && "/RestAPI/logonagent/mfa/preauth".equalsIgnoreCase(requestURI)
                     && request.getParameter("isDomainMachine") != null) {
                     boolean isDomainMachine = Boolean.parseBoolean(request.getParameter("isDomainMachine"));
                     String domainName = request.getParameter("domainName");
                     if (isDomainMachine && !DomainHandler.isDomainExist(domainName)) {
                        logger.log(Level.SEVERE, "LogonAgentAPIAuthorizer :: isAuthorized : Domain not available.");
                        throw new Exception("DOMAIN_NOT_AVAILABLE");
                     }

                     if (!isDomainMachine && !ADSSPPersUtil.isLocalUserFeatureEnabled()) {
                        logger.log(Level.SEVERE, "LogonAgentAPIAuthorizer :: isAuthorized : Local user MFA settings is not enabled.");
                        throw new Exception("DOMAIN_NOT_AVAILABLE");
                     }
                  }
               }

               if (StringUtil.isEmpty(secretKey)) {
                  logger.log(
                     Level.SEVERE,
                     "LogonAgentAPIAuthorizer :: isAuthorized : Permission denied since invalid app or Secret key for the app is not yet generated."
                  );
                  throw new Exception("INVALID_AUTH_REQUEST_DATA");
               } else {
                  String hmacHash = SecurityHandler.getHMACHash(secretKey, authHashData, "HmacSHA256");
                  if (!StringUtil.isEmpty(hmacHash)) {
                     if (authHash.equals(Base64.encodeBase64String(hmacHash.getBytes()))) {
                        LogonAgentAPIHandler.setCurrentAgentId(agentId);
                        String apiURI = CommonUtil.getRelativeRequestURI(request);
                        final String finalApiURI = getAPIURI(apiURI);
                        Boolean isLicensed = LicenseComponentUtil.validateLogonAgentLicense(request, finalApiURI);
                        if (!isLicensed) {
                           if (finalApiURI.endsWith("/RestAPI/logonagent/mfa/preauth")) {
                              throw new Exception("LOGON_AGENT_EMFA_LICENSE_INSUFFICIENT");
                           }

                           throw new Exception("LOGON_AGENT_LICENSE_INSUFFICIENT");
                        }

                        (new Thread() {
                              @Override
                              public void run() {
                                 try {
                                    LogonAgentUtils.updateLastAccessTime(agentId);
                                    LogonAgentAPIHandler.syncAgentComputerDetails(request, agentId, finalApiURI);
                                 } catch (Exception var2) {
                                    LogonAgentAPIAuthorizer.logger
                                       .log(
                                          Level.SEVERE, "LogonAgentAPIAuthorizer :: isAuthorized : Exception at updateLastAccessTime() - " + var2.getMessage()
                                       );
                                 }
                              }
                           })
                           .start();
                        logger.log(Level.INFO, "LogonAgentAPIAuthorizer :: isAuthorized :  Going to Return True...");
                        request.getSession().setAttribute("UNIQUE_MAPPING_ID", OfflineMFAHandler.getAgentUniqueMappingId(agentId));
                        return true;
                     }

                     logger.log(Level.INFO, "LogonAgentAPIAuthorizer :: isAuthorized : Authorization failed due to authorization header mismatch");
                  }

                  return false;
               }
            }
         } else {
            throw new Exception("INVALID_AUTH_HEADER");
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "LogonAgentAPIAuthorizer :: isAuthorized : Exception - " + var12.getMessage());
         throw var12;
      }
   }

   public void cleanupTask(HttpServletRequest httpServletRequest, HttpServletResponse httpServletResponse) {
      LogonAgentAPIHandler.clearCurrentAgentId();
      LogonAgentAPIHandler.clearFeatureList();
   }

   private static String getAuthHashData(HttpServletRequest request) throws Exception {
      StringBuilder apiRequestData = new StringBuilder();
      String contentType = request.getHeader("Content-Type");
      if (!StringUtil.isEmpty(contentType) && "application/x-www-form-urlencoded".equalsIgnoreCase(contentType)) {
         String date = request.getHeader("idm-date");
         if (!StringUtil.isEmpty(date)) {
            SimpleDateFormat rfc2822DateFormat = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.ENGLISH);
            rfc2822DateFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date dateObj = rfc2822DateFormat.parse(date);
            long timeDelay = Math.abs(new Date().getTime() - dateObj.getTime());
            String authVariance = ADSSPPersUtil.getSyMParameter("AGENT_API_AUTH_VARIANCE", true);
            int configuredAcceptTimeDelay = 90;
            if (authVariance != null) {
               try {
                  configuredAcceptTimeDelay = Math.max(Math.min(Integer.parseInt(authVariance), 600), 90);
               } catch (Exception var11) {
                  logger.log(Level.WARNING, "LogonAgentAPIAuthorizer :: Given AGENT_API_AUTH_VARIANCE value not be a valid number");
               }
            }

            if (timeDelay >= configuredAcceptTimeDelay * 1000) {
               logger.log(
                  Level.WARNING,
                  "LogonAgentAPIAuthorizer :: getAuthHashData : Time varies more than {0} seconds : Invalid request or the time is not in sync between the client and ADSelfService Plus server",
                  configuredAcceptTimeDelay
               );
               throw new Exception("AUTH_FAILED");
            } else {
               apiRequestData.append(date);
               apiRequestData.append(request.getMethod());
               String apiURI = CommonUtil.getRelativeRequestURI(request);
               String var13 = getAPIURI(apiURI);
               if (var13 == null) {
                  logger.log(Level.WARNING, "LogonAgentAPIAuthorizer :: URL is not allowed : " + request.getRequestURI());
                  throw new Exception("URI_NOT_ALLOWED - " + request.getRequestURI());
               } else {
                  apiRequestData.append(var13);
                  return apiRequestData.toString();
               }
            }
         } else {
            logger.log(Level.WARNING, "LogonAgentAPIAuthorizer :: getAuthHashData : Invalid Date header");
            throw new Exception("INVALID_AUTH_REQUEST_DATA");
         }
      } else {
         logger.log(Level.WARNING, "LogonAgentAPIAuthorizer :: getAuthHashData : Invalid Content-Type header");
         throw new Exception("INVALID_AUTH_REQUEST_DATA");
      }
   }

   private static String getBasicAuthorization(HttpServletRequest request) throws IllegalArgumentException {
      String authScheme = "Basic ";
      String authzHeader = request.getHeader("Authorization");
      if (!StringUtil.isEmpty(authzHeader) && authzHeader.startsWith("Basic ")) {
         return authzHeader.substring("Basic ".length());
      } else {
         throw new IllegalArgumentException("INVALID_AUTH_REQUEST_DATA");
      }
   }

   public static String getAPIURI(String requestURI) {
      for (String apiUrl : allowedAPIUrls) {
         if (requestURI.equals(apiUrl)) {
            return apiUrl;
         }
      }

      return null;
   }

   public Properties getErrorProperties(String errorCode) {
      return this.getErrorProperties(errorCode, null);
   }

   public Properties getErrorProperties(String errorCode, Properties params) {
      Properties props = LogonAgentAPIHandler.getErrorProperties(errorCode);
      logger.log(Level.WARNING, "LogonAgentAPIAuthorizer :: getErrorProperties : errorCode - " + errorCode);
      return props;
   }
}
