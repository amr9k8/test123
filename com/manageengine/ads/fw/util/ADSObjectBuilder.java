package com.manageengine.ads.fw.util;

import com.manageengine.ads.fw.anomalydetection.AnomalyDetectionInterface;
import com.manageengine.ads.fw.appspane.AppsPaneProvider;
import com.manageengine.ads.fw.authentication.twofactor.ADSSkipTwoFactorConfigInterface;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorInterface;
import com.manageengine.ads.fw.authorization.ModuleAuthProvider;
import com.manageengine.ads.fw.authorization.authtoken.ADSAuthTokenInterface;
import com.manageengine.ads.fw.common.delegation.TechnicianInterface;
import com.manageengine.ads.fw.db.changedb.ChangeDBImpl;
import com.manageengine.ads.fw.db.restore.RestoreProcessor;
import com.manageengine.ads.fw.mail.MailInterface;
import com.manageengine.ads.fw.onpremise.audit.AuditInterface;
import com.manageengine.ads.fw.onpremise.filetamperdetection.FileTamperDetectionActionInterface;
import com.manageengine.ads.fw.onpremise.loadbalancing.LoadBalancerPreCheck;
import com.manageengine.ads.fw.onpremise.loadbalancing.balancer.membrane.ADSCustomDispatchStrategy;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterMessageListener;
import com.manageengine.ads.fw.onpremise.securityhardening.SecurityHardeningInterface;
import com.manageengine.ads.fw.security.SecurityCipher;
import com.manageengine.ads.fw.sms.SMSInterface;
import com.manageengine.ads.fw.ssl.SSLInterface;
import com.manageengine.ads.fw.util.module.ModuleChangeListener;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

public class ADSObjectBuilder {
   private static ADSObjectBuilder instance;
   private JSONObject defaultImplMapping;
   private JSONObject objCache = new JSONObject() {
      public Object get(String key) throws JSONException {
         if (this.has(key)) {
            return super.get(key);
         } else {
            try {
               ADSObjectBuilder.getInstance().createObject(key);
               return super.get(key);
            } catch (Exception var3) {
               return null;
            }
         }
      }
   };

   private String getDefaultImpl(String name) {
      return this.defaultImplMapping.optString(name, null);
   }

   private ADSObjectBuilder() throws Exception {
      this.defaultImplMapping = new JSONObject(
         new JSONTokener(
            "{\"SSL_HANDLER_IMPL\":\"com.manageengine.ads.fw.ssl.SSLImpl\",\"TECHNICIAN_HANDLER_IMPL\":\"com.manageengine.ads.fw.onpremise.delegation.TechnicianHandler\",\"APPSPANE_PROVIDER_IMPL\":\"com.manageengine.ads.fw.appspane.AppsPaneProvider\",\"ADSF_DATA_PROVIDER\":\"com.manageengine.ads.fw.util.ProductDataProvider\",\"ADS_AUTHTOKEN_IMPL\":\"com.manageengine.ads.fw.authorization.authtoken.ADSAuthTokenInterfaceImpl\",\"ADSF_MODULE_LISTENER_IMPL\":\"com.manageengine.ads.fw.util.module.ModuleChangeListenerImpl\",\"MODULE_AUTH_PROVIDER\":\"com.manageengine.ads.fw.authorization.DefaultModuleAuthProvider\",\"MAIL_HANDLER_IMPL\":\"com.manageengine.ads.fw.mail.impl.MailInterfaceImpl\",\"API_MAIL_HANDLER_IMPL\":\"com.manageengine.ads.fw.mail.impl.APIMailInterfaceImpl\",\"SMS_HANDLER_IMPL\":\"com.manageengine.ads.fw.sms.SMSHandler\",\"TFA_AUTHENTICATOR_IMPL\":\"com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorAuthenticatorImpl\",\"ENCRYPTION_PROVIDER_CLASS\":\"com.manageengine.ads.fw.security.AES256BlockCipher\",\"SECURITY_HARDENING_IMPL\":\"com.manageengine.ads.fw.onpremise.securityhardening.SecurityHardeningImpl\",\"INCIDENT_MANAGEMENT_LISTENER_IMPL\":\"com.manageengine.ads.fw.common.incident.IncidentManagementListenerImpl\",\"DB_RESTORE_PROCESSOR_IMPL\":\"com.manageengine.ads.fw.db.restore.DefaultRestoreProcessorImpl\",\"ANOMALY_DETECTION_INTERFACE_IMPL\":\"com.manageengine.ads.fw.anomalydetection.AnomalyDetectionImpl\",\"ADS_DBMIGRATION_IMPL_CLASS\":\"com.manageengine.ads.fw.db.changedb.ChangeDBImpl\",\"AUDIT_IMPL_CLASS\":\"com.manageengine.ads.fw.onpremise.audit.AuditImpl\",\"LB_CUSTOM_DISPATCH_STRATEGY\":\"com.manageengine.ads.fw.onpremise.loadbalancing.balancer.membrane.ADSCustomDispatchStrategy\",\"FILE_TAMPER_DETECTION_TAMPERED_ACTION_IMPL\":\"com.manageengine.ads.fw.onpremise.filetamperdetection.FileTamperDetectionActionImpl\"}"
         )
      );
   }

   public static ADSObjectBuilder getInstance() throws Exception {
      if (instance == null) {
         instance = new ADSObjectBuilder();
      }

      return instance;
   }

   private void createObject(String key) throws Exception {
      String className;
      if ((className = CommonUtil.getProductParamValue(key)) == null) {
         className = this.getDefaultImpl(key);
      }

      Class classToInvoke = Class.forName(className);
      this.objCache.put(key, classToInvoke.cast(classToInvoke.newInstance()));
   }

   public ADSTwoFactorInterface getTFAAuthenticatorImpl() throws Exception {
      return (ADSTwoFactorInterface)this.objCache.get("TFA_AUTHENTICATOR_IMPL");
   }

   public SMSInterface getSMSHandlerImpl() throws Exception {
      return (SMSInterface)this.objCache.get("SMS_HANDLER_IMPL");
   }

   public MailInterface getMailImpl() throws Exception {
      return (MailInterface)this.objCache.get("MAIL_HANDLER_IMPL");
   }

   public MailInterface getAPIMailImpl() throws Exception {
      return (MailInterface)this.objCache.get("API_MAIL_HANDLER_IMPL");
   }

   public SSLInterface getSSLImpl() throws Exception {
      return (SSLInterface)this.objCache.get("SSL_HANDLER_IMPL");
   }

   public TechnicianInterface getTechnicianHandlerImpl() throws Exception {
      return (TechnicianInterface)this.objCache.get("TECHNICIAN_HANDLER_IMPL");
   }

   public AppsPaneProvider getAppsPaneProvider() throws Exception {
      return (AppsPaneProvider)this.objCache.get("APPSPANE_PROVIDER_IMPL");
   }

   public ProductDataProvider getProductDataProviderImpl() throws Exception {
      return (ProductDataProvider)this.objCache.get("ADSF_DATA_PROVIDER");
   }

   public ADSAuthTokenInterface getADSAuthTokenInterfaceImpl() throws Exception {
      return (ADSAuthTokenInterface)this.objCache.get("ADS_AUTHTOKEN_IMPL");
   }

   public ClusterMessageListener getClusterMessageListenerImpl() throws JSONException {
      return (ClusterMessageListener)this.objCache.get("CLUSTER_MESSAGE_LISTENER");
   }

   public ADSCustomDispatchStrategy getClusterCustomDispatchStrategyListenerImpl() throws JSONException {
      return (ADSCustomDispatchStrategy)this.objCache.get("LB_CUSTOM_DISPATCH_STRATEGY");
   }

   public ModuleChangeListener getModuleChangeListenerImpl() throws Exception {
      return (ModuleChangeListener)this.objCache.get("ADSF_MODULE_LISTENER_IMPL");
   }

   public ModuleAuthProvider getModuleAuthProviderImpl() throws Exception {
      return (ModuleAuthProvider)this.objCache.get("MODULE_AUTH_PROVIDER");
   }

   public LoadBalancerPreCheck getLBPrecheckInnterface() throws Exception {
      return (LoadBalancerPreCheck)this.objCache.get("LB_PRE_CHECK_IMPL");
   }

   public SecurityCipher getEncryptionProvider() throws Exception {
      return (SecurityCipher)this.objCache.get("ENCRYPTION_PROVIDER_CLASS");
   }

   public SecurityHardeningInterface getSecurityHardeningImpl() throws Exception {
      return (SecurityHardeningInterface)this.objCache.get("SECURITY_HARDENING_IMPL");
   }

   public ADSSkipTwoFactorConfigInterface getSkipTFAImpl() throws Exception {
      return (ADSSkipTwoFactorConfigInterface)this.objCache.get("SKIP_TWO_FACTOR_IMPL_CLASS");
   }

   public RestoreProcessor getDBRestoreProcessorImpl() throws Exception {
      return (RestoreProcessor)this.objCache.get("DB_RESTORE_PROCESSOR_IMPL");
   }

   public AnomalyDetectionInterface getAnomalyDetectionImpl() throws Exception {
      return (AnomalyDetectionInterface)this.objCache.get("ANOMALY_DETECTION_INTERFACE_IMPL");
   }

   public ChangeDBImpl getChangeDBImpl() throws Exception {
      return (ChangeDBImpl)this.objCache.get("ADS_DBMIGRATION_IMPL_CLASS");
   }

   public AuditInterface getAuditImpl() throws Exception {
      return (AuditInterface)this.objCache.get("AUDIT_IMPL_CLASS");
   }

   public FileTamperDetectionActionInterface getFileTamperDetectionActionImpl() throws Exception {
      return (FileTamperDetectionActionInterface)this.objCache.get("FILE_TAMPER_DETECTION_TAMPERED_ACTION_IMPL");
   }
}
