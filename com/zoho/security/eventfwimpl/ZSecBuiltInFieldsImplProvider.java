package com.zoho.security.eventfwimpl;

import com.adventnet.iam.IAMUtil;
import com.adventnet.iam.IAMUtil.TokenType;
import com.adventnet.iam.security.ActionRule;
import com.adventnet.iam.security.SecurityFilterProperties;
import com.adventnet.iam.security.SecurityRequestWrapper;
import com.adventnet.iam.security.SecurityUtil;
import com.zoho.logs.logclient.LogClientThreadLocal;
import com.zoho.security.eventfw.CalleeInfo;
import com.zoho.security.eventfw.ExecutionTimer;
import com.zoho.security.eventfw.builtinfieldsImpl.BuiltInFieldsProvider;
import com.zoho.security.eventfw.config.DataFields;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;

public class ZSecBuiltInFieldsImplProvider implements BuiltInFieldsProvider {
   public static final Logger LOGGER = Logger.getLogger(ZSecBuiltInFieldsImplProvider.class.getName());
   private static Object logClientThreadLocalClass = null;

   public void fillData(Map<String, Object> params, DataFields builtInField, ExecutionTimer timer, CalleeInfo calleeInfo) {
      ZSecBuiltInFieldsImplProvider.FIELD_NAMES fieldName = ZSecBuiltInFieldsImplProvider.FIELD_NAMES.valueOfDataField(builtInField);
      if (fieldName != null) {
         switch (fieldName) {
            case LOG_ID:
               String requestId = logClientThreadLocalClass != null ? LogClientThreadLocal.getRequestID() : null;
               if (requestId != null) {
                  params.put(ZSecBuiltInFieldsImplProvider.FIELD_NAMES.LOG_ID.name(), requestId);
               }

               return;
            default:
               HttpServletRequest request = SecurityUtil.getCurrentRequest();
               ActionRule rule = null;
               if (request != null) {
                  try {
                     switch (fieldName) {
                        case URI:
                           params.put(ZSecBuiltInFieldsImplProvider.FIELD_NAMES.URI.name(), request.getRequestURI());
                           return;
                        case METHOD:
                           params.put(ZSecBuiltInFieldsImplProvider.FIELD_NAMES.METHOD.name(), request.getMethod());
                           return;
                        case REFERRER:
                           params.put(ZSecBuiltInFieldsImplProvider.FIELD_NAMES.REFERRER.name(), request.getHeader("Referer"));
                           return;
                        case USER_AGENT:
                           params.put(ZSecBuiltInFieldsImplProvider.FIELD_NAMES.USER_AGENT.name(), request.getHeader("User-Agent"));
                           return;
                        case USER_ZUID:
                           if (SecurityFilterProperties.isUsingIAMImpl()) {
                              String zuid = getCurrentUserZUID(request);
                              if (zuid != null) {
                                 params.put(ZSecBuiltInFieldsImplProvider.FIELD_NAMES.USER_ZUID.name(), zuid);
                              }
                           }

                           return;
                        case CLIENT:
                           ZSecBuiltInFieldsImplProvider.RQ_CLIENT requestClient = null;
                           if (SecurityFilterProperties.isUsingIAMImpl()) {
                              requestClient = getRequestClientUsingIAM(request);
                           }

                           if (requestClient != null) {
                              params.put(ZSecBuiltInFieldsImplProvider.FIELD_NAMES.CLIENT.name(), requestClient.name());
                           }

                           return;
                        case REMOTE_IP:
                           if (request instanceof SecurityRequestWrapper) {
                              params.put(ZSecBuiltInFieldsImplProvider.FIELD_NAMES.REMOTE_IP.name(), ((SecurityRequestWrapper)request).getRemoteUserIPAddr());
                           } else {
                              params.put(ZSecBuiltInFieldsImplProvider.FIELD_NAMES.REMOTE_IP.name(), request.getRemoteAddr());
                           }

                           return;
                        case SS_SERVLET_PATH:
                           params.put(ZSecBuiltInFieldsImplProvider.FIELD_NAMES.SS_SERVLET_PATH.name(), request.getServletPath());
                           return;
                        case SS_PATH_INFO:
                           params.put(ZSecBuiltInFieldsImplProvider.FIELD_NAMES.SS_PATH_INFO.name(), request.getPathInfo());
                           return;
                        case WC_URI_PREFIX:
                           rule = getActionRule(request);
                           if (rule != null) {
                              params.put(ZSecBuiltInFieldsImplProvider.FIELD_NAMES.WC_URI_PREFIX.name(), rule.getPrefix());
                           }

                           return;
                        case WC_URI:
                           rule = getActionRule(request);
                           if (rule != null) {
                              params.put(ZSecBuiltInFieldsImplProvider.FIELD_NAMES.WC_URI.name(), rule.getPath());
                           }

                           return;
                        case WC_METHOD:
                           rule = getActionRule(request);
                           if (rule != null) {
                              params.put(ZSecBuiltInFieldsImplProvider.FIELD_NAMES.WC_METHOD.name(), rule.getMethod());
                           }

                           return;
                        case WC_OPERATION:
                           rule = getActionRule(request);
                           if (rule != null) {
                              params.put(ZSecBuiltInFieldsImplProvider.FIELD_NAMES.WC_OPERATION.name(), rule.getOperationValue());
                           }

                           return;
                        default:
                           return;
                     }
                  } catch (Exception var9) {
                     LOGGER.log(Level.WARNING, "Exception \"{0}\" ocurred while getting field \"{1}\"", new Object[]{var9.getMessage(), fieldName});
                  } catch (Throwable var10) {
                     LOGGER.log(Level.WARNING, "Error \"{0}\" ocurred while getting field \"{1}\"", new Object[]{var10.getMessage(), fieldName});
                  }
               }
         }
      }
   }

   private static ActionRule getActionRule(HttpServletRequest request) {
      return request instanceof SecurityRequestWrapper ? ((SecurityRequestWrapper)request).getURLActionRule() : null;
   }

   private static String getCurrentUserZUID(HttpServletRequest request) {
      if (request instanceof SecurityRequestWrapper) {
         SecurityRequestWrapper srw = (SecurityRequestWrapper)request;
         if (SecurityUtil.isValid(srw.getOrgUser())) {
            return srw.getOrgUser();
         }
      }

      return request.getUserPrincipal() != null ? request.getUserPrincipal().getName() : null;
   }

   private static ZSecBuiltInFieldsImplProvider.RQ_CLIENT getRequestClientUsingIAM(HttpServletRequest request) {
      TokenType tokenType = IAMUtil.getCurrentTokenType();
      if (tokenType != null) {
         return IAMUtil.getCurrentTokenType() == TokenType.TICKET ? ZSecBuiltInFieldsImplProvider.RQ_CLIENT.WEB : ZSecBuiltInFieldsImplProvider.RQ_CLIENT.API;
      } else {
         return null;
      }
   }

   static {
      ClassLoader cl = Thread.currentThread().getContextClassLoader();
      String ceClassName = "com.zoho.logs.logclient.LogClientThreadLocal";

      try {
         logClientThreadLocalClass = cl.loadClass(ceClassName);
         LOGGER.log(Level.WARNING, "LogClientThreadLocalClass Loaded Successfully. Class Name : {0} ", new Object[]{ceClassName});
      } catch (ClassNotFoundException var3) {
         LOGGER.log(Level.WARNING, "Unable to Load LogClientThreadLocalClass . Class Name : {0}, Exception {1}", new Object[]{ceClassName, var3});
      }
   }

   private static enum FIELD_NAMES {
      LOG_ID,
      URI,
      METHOD,
      USER_ZUID,
      REMOTE_IP,
      CLIENT,
      SS_SERVLET_PATH,
      SS_PATH_INFO,
      WC_URI_PREFIX,
      WC_URI,
      WC_METHOD,
      WC_OPERATION,
      REFERRER,
      USER_AGENT;

      static ZSecBuiltInFieldsImplProvider.FIELD_NAMES valueOfDataField(DataFields dataField) {
         try {
            return valueOf(dataField.getName());
         } catch (IllegalArgumentException var2) {
            return null;
         }
      }
   }

   private static enum RQ_CLIENT {
      WEB,
      API;
   }
}
