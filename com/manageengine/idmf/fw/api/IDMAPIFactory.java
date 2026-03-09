package com.manageengine.idmf.fw.api;

import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.idmf.fw.authentication.adapter.IDMAuthenticationAdapter;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPDataProviderInterface;
import com.manageengine.idmf.fw.conditionalaccess.policies.factoranalyzers.CAPDevicesAPI;
import com.manageengine.idmf.fw.export.IDMExportTaskInterface;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMApplicationsInterface;
import com.manageengine.idmf.fw.iamapps.server.scim.IDMSCIMInterface;
import com.manageengine.idmf.fw.license.IDMLicenseInterface;
import com.manageengine.idmf.fw.license.manage.IDMManageLicenseInterface;
import com.manageengine.idmf.fw.mail.IDMMailerInterface;
import com.manageengine.idmf.fw.mfa.MFADataProviderInterface;
import com.manageengine.idmf.fw.reports.IDMReportGenerationInteface;
import com.manageengine.idmf.fw.sas.IDMIAMInterface;
import com.manageengine.idmf.fw.scheduler.IDMSchedulerInterface;
import com.manageengine.idmf.fw.user.IDMUserInterface;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;

public class IDMAPIFactory extends ObjectFactory {
   private static final Logger LOGGER = Logger.getLogger(IDMAPIFactory.class.getName());
   private static ObjectFactory objectFactory;
   private static IDMAPIFactory instance = null;

   protected IDMAPIFactory() throws Exception {
   }

   public static IDMUserInterface getUserImpl() {
      return (IDMUserInterface)objectFactory.getImpl("IDM_USER_IMPL", new boolean[0]);
   }

   public static IDMSchedulerInterface getSchedulerImpl() {
      return (IDMSchedulerInterface)objectFactory.getImpl("SCHEDULER_IMPL", new boolean[0]);
   }

   public static IDMManageLicenseInterface getManageLicenseImpl() {
      return (IDMManageLicenseInterface)objectFactory.getImpl("IDM_MANAGE_LICENSE_IMPL", new boolean[0]);
   }

   public static IDMLicenseInterface getLicenseImpl() {
      return (IDMLicenseInterface)objectFactory.getImpl("IDM_LICENSE_IMPL", new boolean[0]);
   }

   public static IDMReportGenerationInteface getReportGenerationDetailsImpl() {
      return (IDMReportGenerationInteface)objectFactory.getImpl("REPORT_GENERATION_IMPL", new boolean[0]);
   }

   public static IDMExportTaskInterface getExportTaskImpl() {
      return (IDMExportTaskInterface)objectFactory.getImpl("EXPORT_TASK_IMPL", new boolean[0]);
   }

   public static IDMMailerInterface getMailConfigurationImpl() {
      return (IDMMailerInterface)objectFactory.getImpl("MAIL_CONFIGURATION_IMPL", new boolean[0]);
   }

   public static IDMApplicationsInterface getIdmApplicationsImpl() throws JSONException {
      return (IDMApplicationsInterface)objectFactory.getImpl("IDM_APPLICATIONS", new boolean[0]);
   }

   public static IDMSCIMInterface getIdmSCIMImpl() throws JSONException {
      return (IDMSCIMInterface)objectFactory.getImpl("IDM_SCIM_APPLICATIONS", new boolean[0]);
   }

   public static IDMIAMInterface getIDMIAMImpl() throws JSONException {
      return (IDMIAMInterface)objectFactory.getImpl("IDM_IAM_IMPL", new boolean[0]);
   }

   public static IDMAuthenticationAdapter getIDMAuthenticationAdapter() {
      return (IDMAuthenticationAdapter)objectFactory.getImpl("AUTHENTICATION_IMPL_CLASS", new boolean[0]);
   }

   public static String getProperty(String key, String defaultValue) {
      String className = ObjectFactory.getProperty(key);
      return className == null ? defaultValue : className;
   }

   public CAPDataProviderInterface getCAPDataProvider() {
      return (CAPDataProviderInterface)objectFactory.getImpl("CONDITIONAL_ACCESS_IMPL", new boolean[0]);
   }

   public CAPDevicesAPI getCAPDevicesAPI() {
      return (CAPDevicesAPI)objectFactory.getImpl("CONDITIONAL_ACCESS_DEVICES_API", new boolean[0]);
   }

   public MFADataProviderInterface getMFADataProvider() {
      return (MFADataProviderInterface)this.getImpl("MFA_DATA_PROVIDER_IMPL", new boolean[0]);
   }

   public static synchronized IDMAPIFactory getInstance() {
      try {
         if (instance == null) {
            instance = new IDMAPIFactory();
         }
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var1);
      }

      return instance;
   }

   static {
      try {
         objectFactory = ObjectFactory.getInstance();
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Error while initialising object_factory ", (Throwable)var1);
      }
   }
}
