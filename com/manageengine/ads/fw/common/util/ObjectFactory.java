package com.manageengine.ads.fw.common.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.api.RestAPIAdapter;
import com.manageengine.ads.fw.common.cache.CacheAdapter;
import com.manageengine.ads.fw.common.db.DBAdapter;
import com.manageengine.ads.fw.common.delegation.EndpointInterface;
import com.manageengine.ads.fw.common.delegation.role.RoleListener;
import com.manageengine.ads.fw.common.export.adapter.ExportAdapter;
import com.manageengine.ads.fw.common.feature.FeatureAdapter;
import com.manageengine.ads.fw.common.file.FileAdapter;
import com.manageengine.ads.fw.common.license.LicenseAdapter;
import com.manageengine.ads.fw.common.notifications.NotificationAdapter;
import com.manageengine.ads.fw.common.product.ProductAdapter;
import com.manageengine.ads.fw.common.proxy.ProxyAdapter;
import com.manageengine.ads.fw.common.scheduler.SchedulerAdapter;
import com.manageengine.ads.fw.common.security.ADSAsymmetricEnDecrypt;
import com.manageengine.ads.fw.common.servlet.ServletForwardInterface;
import com.manageengine.ads.fw.common.table.ClientTableDBMetaInterface;
import com.manageengine.ads.fw.common.table.request.handler.data.RequestDataAdapter;
import com.manageengine.ads.fw.common.user.RoleAdapter;
import com.manageengine.ads.fw.common.user.UserAdapter;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class ObjectFactory {
   private static final Logger LOGGER = Logger.getLogger(ObjectFactory.class.getName());
   private static Properties dbProperties = null;
   private static Properties serviceProperties = null;
   private static Properties classLoaderProperties = null;
   private static final String SERVER_HOME = System.getProperty("server.home");
   private static String serviceName = System.getProperty("service.name");
   private static final String DB_CONF_PATH = SERVER_HOME + File.separator + "conf" + File.separator + "commondb.properties";
   private static final String SERVICE_CONF_PATH = SERVER_HOME + File.separator + "conf" + File.separator + "service.properties";
   private static final String CLASSLOADER_PROPS_PATH = SERVER_HOME + File.separator + "conf" + File.separator + "classloader.properties";
   private static ObjectFactory instance;
   private static JSONObject defaultImplMapping;
   private static JSONObject objCache = new JSONObject() {
      public Object get(String key) throws JSONException {
         if (this.has(key)) {
            return super.get(key);
         } else {
            try {
               ObjectFactory.getInstance().createObject(key);
               return super.opt(key);
            } catch (Exception var3) {
               ObjectFactory.LOGGER.log(Level.SEVERE, "Error occured while creating object for key " + key, (Throwable)var3);
               return null;
            }
         }
      }
   };

   protected ObjectFactory() throws Exception {
      defaultImplMapping = new JSONObject(
         "{\"DB_IMPL_CLASS\":\"com.manageengine.ads.fw.onpremise.db.OnPremDBImpl\",\"ROLE_IMPL_CLASS\":\"com.manageengine.ads.fw.onpremise.user.OnPremRoleAdapterImpl\",\"NOTIFICATION_IMPL_CLASS\":\"com.manageengine.ads.fw.onpremise.notifications.OnPremNotificationImpl\",\"USER_IMPL_CLASS\":\"com.manageengine.ads.fw.onpremise.user.OnPremUserImpl\",\"FILE_IMPL_CLASS\":\"com.manageengine.ads.fw.onpremise.file.OnPremFileImpl\",\"DBUTIL_IMPL_CLASS\":\"com.manageengine.ads.fw.onpremise.db.OnPremDBUtilImpl\",\"PRODUCT_ADAPTER\":\"com.manageengine.ads.fw.onpremise.product.OnpremProductImpl\",\"CACHE_IMPL\":\"com.manageengine.ads.fw.onpremise.cache.OnPremCacheImpl\",\"EXPORT_IMPL_CLASS\":\"com.manageengine.ads.fw.onpremise.export.OnPremExportImpl\",\"EXPORT_PASSWORD_IMPL_CLASS\":\"com.manageengine.ads.fw.common.export.DefaultExportPasswordImpl\",\"EXPORT_DATA_SOURCE_IMPL_CLASS\":\"com.manageengine.ads.fw.common.export.itext.datasource.ListDataSource\",\"SERVLET_FORWARD_IMPL\":\"com.manageengine.ads.fw.common.servlet.ServletForwardHandler\",\"COMPLIANCE_IMPL_CLASS\":\"com.manageengine.ads.fw.onpremise.compliance.OnPremComplianceImpl\",\"LAYOUT_CUSTOMIZATION_ADAPTER\":\"com.manageengine.ads.fw.common.layout.customization.LayoutCustomizationAdapter\",\"CENTRALISED_TECHNICIAN_IMPL\":\"com.manageengine.ads.fw.onpremise.delegation.DefaultCentralisedTechnicianImpl\",\"LAYOUT_ADAPTER_IMPL_CLASS\":\"com.manageengine.ads.fw.common.layout.DefaultLayoutAdapterImpl\",\"ASYMMETRIC_ALGORITHM_IMPL_CLASS\":\"com.manageengine.ads.fw.common.security.RSAEnDecryptImpl\",\"FEATURE_IMPL_CLASS\":\"com.manageengine.ads.fw.onpremise.feature.OnPremFeatureAdapter\",\"ROLE_LISTENER_IMPL\":\"com.manageengine.ads.fw.common.delegation.role.RoleListenerImpl\",\"SCHEDULER_IMPL_CLASS\":\"com.manageengine.ads.fw.onpremise.scheduler.OnPremSchedulerImpl\",\"UI_TABLE_VIEW_ADAPTER_IMPL_CLASS\":\"com.manageengine.ads.fw.common.table.filter.ADSUITableViewAdapterImpl\",\"CLIENT_TABLE_DB_DATA_FORMATTER_IMPL_CLASS\":\"com.manageengine.ads.fw.common.table.datasource.ClientDBDataFormatter\",\"CLIENT_TABLE_DB_ADAPTER\":\"com.manageengine.ads.fw.common.table.ClientTableDBMetaHandler\",\"PASSWORD_RESET_IMPL_CLASS\":\"com.manageengine.ads.fw.onpremise.resetpassword.DefaultPasswordResetImpl\",\"PROXY_IMPL_CLASS\":\"com.manageengine.ads.fw.onpremise.proxy.OnPremProxyImpl\",\"PERFCOUNTER_PRODUCT_HANDLER_IMPL\":\"com.manageengine.ads.fw.onpremise.systemdiagnostics.performancecounter.PerfCounterProductHandlerImpl\",\"IPRESTRICTION_IMPL_CLASS\":\"com.manageengine.ads.fw.iprestriction.IPRestrictionImpl\",\"SEARCH_TOP_LEAST_DATA_HANDLER_IMPL\":\"com.manageengine.ads.fw.common.logsourceconfig.ADSSearchTopLeastDataHandlerImpl\",\"COMPLIANCE_GPO_IMPL_CLASS\":\"com.manageengine.ads.fw.onpremise.compliance.gpo.ComplianceGPOImpl\",\"ADSYNC_HANDLER\":\"com.manageengine.ads.fw.onpremise.adsync.OnPremADSyncHandler\",\"ADSYNC_DBHANDLER\":\"com.manageengine.ads.fw.onpremise.adsync.handler.OnPremADSyncDBHandler\",\"MULTIDC_HANDLER\":\"com.manageengine.ads.fw.onpremise.adsync.dbhandler.MultiDCHandler\",\"REQUEST_DATA_IMPL\":\"com.manageengine.ads.fw.onpremise.requestdata.OnPremRequestDataImpl\",\"REST_API_IMPL_CLASS\":\"com.manageengine.ads.fw.common.api.DefaultRestAPIAdapterImpl\",\"PASSWORD_POLICY_IMPL_CLASS\":\"com.manageengine.ads.fw.onpremise.passwordpolicy.DefaultPasswordPolicyImpl\",\"COMPLIANCE_ANALYSIS_SCHEDULE_EXECUTOR_IMPL\":\"com.manageengine.ads.fw.onpremise.compliance.analyzer.ComplianceAnalysisScheduleExecutorImpl\",\"HEALTH_MONITOR_DATA_PROVIDER\":\"com.manageengine.ads.fw.onpremise.healthmonitor.adapter.HealthDataProviderImpl\",\"PPE_VALIDATOR_IMPL_CLASS\":\"com.manageengine.ads.fw.ids.selfservice.passwordpolicy.PasswordPolicyValidator\",\"PPE_DICTIONARY_IMPL_CLASS\":\"com.manageengine.ads.fw.ids.selfservice.passwordpolicy.dictionary.OnPremPasswordPolicyDictImpl\",\"EXTENSION_MANAGER\":\"com.manageengine.ads.fw.extensions.common.ExtensionManager\",\"EXTENSION_PROFILE_MANAGER\":\"com.manageengine.ads.fw.extensions.common.profile.ExtensionProfileManager\",\"WEB_TAB_ADAPTER_IMPL\":\"com.manageengine.ads.fw.common.layout.webTab.DefaultWebTabAdapterImpl\"}"
      );
      if (new File(DB_CONF_PATH).exists()) {
         dbProperties = getProperties(DB_CONF_PATH);
      }

      serviceProperties = new Properties();
      if (new File(SERVICE_CONF_PATH).exists()) {
         serviceProperties = getProperties(SERVICE_CONF_PATH);
      }

      classLoaderProperties = new Properties();
      if (new File(CLASSLOADER_PROPS_PATH).exists()) {
         classLoaderProperties = getProperties(CLASSLOADER_PROPS_PATH);
      }
   }

   public static ObjectFactory getInstance() throws Exception {
      if (instance == null) {
         instance = new ObjectFactory();
      }

      return instance;
   }

   private void createObject(String key) throws Exception {
      String className = getImplClass(key);
      if ("".equals(className)) {
         className = getDefaultImpl(key);
      }

      if (className != null) {
         Object intance;
         try {
            intance = Class.forName(className).getMethod("getInstance").invoke(null);
         } catch (Exception var5) {
            intance = Class.forName(className).newInstance();
         }

         objCache.put(key, intance);
      }
   }

   private static String getDefaultImpl(String name) {
      return defaultImplMapping.optString(name, null);
   }

   public static Properties getProperties(String filePath) {
      Properties properties = new Properties();

      try (InputStream in = new FileInputStream(filePath)) {
         properties.load(in);
      } catch (IOException var15) {
         LOGGER.log(Level.SEVERE, "Exception occurred while loading properties", (Throwable)var15);
      }

      return properties;
   }

   public String getDBProperty(String key) {
      return dbProperties.getProperty(key);
   }

   public DBAdapter getDBAdapter() throws Exception {
      String key = "DB_IMPL_CLASS";
      if (!objCache.has(key)) {
         String className = null;
         if (dbProperties != null) {
            className = dbProperties.getProperty(key);
         }

         if (className == null) {
            className = getDefaultImpl(key);
         }

         objCache.put(key, Class.forName(className).newInstance());
      }

      return (DBAdapter)objCache.get(key);
   }

   public ProxyAdapter getProxyAdapter() throws Exception {
      return (ProxyAdapter)objCache.get("PROXY_IMPL_CLASS");
   }

   public RoleAdapter getRoleAdapter() throws Exception {
      return (RoleAdapter)objCache.get("ROLE_IMPL_CLASS");
   }

   public FeatureAdapter getFeatureAdapter() throws Exception {
      return (FeatureAdapter)objCache.get("FEATURE_IMPL_CLASS");
   }

   public LicenseAdapter getLicenseAdapter() throws Exception {
      return (LicenseAdapter)objCache.get("LICENSE_EXPIRY_IMPL_CLASS");
   }

   public UserAdapter getUserAdapter() throws Exception {
      return (UserAdapter)objCache.get("USER_IMPL_CLASS");
   }

   public NotificationAdapter getNotificationAdapter() throws Exception {
      return (NotificationAdapter)objCache.get("NOTIFICATION_IMPL_CLASS");
   }

   public CacheAdapter getCacheAdapter() throws Exception {
      return (CacheAdapter)objCache.get("CACHE_IMPL");
   }

   public ExportAdapter getExportAdapter() throws Exception {
      return (ExportAdapter)objCache.get("EXPORT_IMPL_CLASS");
   }

   public FileAdapter getFileAdapter() throws Exception {
      return (FileAdapter)objCache.get("FILE_IMPL_CLASS");
   }

   public SchedulerAdapter getScheduler() throws Exception {
      return (SchedulerAdapter)objCache.get("SCHEDULER_IMPL_CLASS");
   }

   public ProductAdapter getProductAdapter() throws Exception {
      return (ProductAdapter)objCache.get("PRODUCT_ADAPTER");
   }

   public RoleListener getRoleListener() throws Exception {
      return (RoleListener)objCache.get("ROLE_LISTENER_IMPL");
   }

   public ServletForwardInterface getServletAdapter() throws Exception {
      return (ServletForwardInterface)objCache.get("SERVLET_FORWARD_IMPL");
   }

   public ADSAsymmetricEnDecrypt getAsymmetricAlgorithmAdapter() throws Exception {
      return (ADSAsymmetricEnDecrypt)objCache.get("ASYMMETRIC_ALGORITHM_IMPL_CLASS");
   }

   public static EndpointInterface getEndpoint() throws Exception {
      return (EndpointInterface)objCache.get("ENDPOINT_PROVIDER_IMPL_CLASS");
   }

   public ClientTableDBMetaInterface getClientDBMetaAdapter() throws Exception {
      return (ClientTableDBMetaInterface)objCache.get("CLIENT_TABLE_DB_ADAPTER");
   }

   public Object getMFAProductInterfaceImpl() throws Exception {
      return objCache.get("MFA_PRODUCT_INTERFACE_IMPL");
   }

   public RestAPIAdapter getRestAPIAdapterImpl() throws Exception {
      return (RestAPIAdapter)objCache.get("REST_API_IMPL_CLASS");
   }

   public static String getServiceName() {
      return serviceName;
   }

   public static String getServiceProperty(String key, String defaultValue) {
      try {
         getInstance();
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting ObjectFactory instance", (Throwable)var3);
      }

      return serviceProperties != null ? serviceProperties.getProperty(key, defaultValue) : null;
   }

   public static Properties getServiceProperties() {
      return serviceProperties != null ? serviceProperties : new Properties();
   }

   public static String getServiceProperty(String key) {
      return getServiceProperty(key, null);
   }

   protected static String getProperty(String key) {
      return classLoaderProperties.getProperty(key);
   }

   public static String getImplClass(String key) {
      String implClass = "";

      try {
         implClass = classLoaderProperties.getProperty(key, "");
         LOGGER.log(Level.INFO, "Key :: {0} - ClassName :: {1}", new Object[]{key, implClass});
         if (!"".equals(implClass)) {
            return implClass;
         }

         Criteria criteria = new Criteria(Column.getColumn("ADSClassLoader", "MODULE_NAME"), key, 0);
         DataObject dataObj = getInstance().getDBAdapter().getPersistenceObject().get("ADSClassLoader", criteria);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow("ADSClassLoader");
            implClass = (String)row.get("IMPL_CLASS");
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting impl class", (Throwable)var5);
      }

      return implClass;
   }

   public Object getInstance(String key, Object... args) {
      try {
         String className = getImplClass(key);
         if ("".equals(className)) {
            className = getDefaultImpl(key);
         }

         Class<?>[] paramTypes = new Class[args.length];
         int i = 0;

         for (Object arg : args) {
            paramTypes[i++] = arg.getClass();
         }

         return Class.forName(className).getDeclaredConstructor(paramTypes).newInstance(args);
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting impl for key :" + key, (Throwable)var10);
         return null;
      }
   }

   public Object getInstance(String key, Class<?>[] paramTypes, Object... args) {
      try {
         String className = getImplClass(key);
         if ("".equals(className)) {
            className = getDefaultImpl(key);
         }

         return Class.forName(className).getDeclaredConstructor(paramTypes).newInstance(args);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting impl for key :" + key, (Throwable)var5);
         return null;
      }
   }

   public Object getImpl(String key, boolean... needNewInstance) {
      try {
         if (needNewInstance.length > 0 && needNewInstance[0]) {
            String className = getImplClass(key);
            if ("".equals(className)) {
               LOGGER.log(Level.INFO, "Key :: {0} - ClassName :: {1}", new Object[]{key, className});
               className = getDefaultImpl(key);
            }

            return className == null ? null : Class.forName(className).newInstance();
         } else {
            return objCache.get(key);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting impl", (Throwable)var4);
         return null;
      }
   }

   public static Object getImplClassObj(String key) {
      try {
         return objCache.get(key);
      } catch (JSONException var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting impl class obj", (Throwable)var2);
         return null;
      }
   }

   public static Class getClassImpl(String key) {
      String className = getImplClass(key);
      if ("".equals(className)) {
         className = getDefaultImpl(key);
         if (className == null) {
            return null;
         }
      }

      try {
         return Class.forName(className);
      } catch (ClassNotFoundException var3) {
         LOGGER.log(Level.WARNING, "Exception while getting class for key {0} and Implementation Class {1}", new Object[]{key, className});
         return null;
      }
   }

   public static String getADSyncHandler() {
      return defaultImplMapping.get("ADSYNC_HANDLER").toString();
   }

   public RequestDataAdapter getRequestDataAdapter() throws Exception {
      return (RequestDataAdapter)objCache.get("REQUEST_DATA_IMPL");
   }
}
