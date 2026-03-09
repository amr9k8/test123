package com.adventnet.iam.security;

import com.adventnet.iam.security.antivirus.AntivirusConfiguration;
import com.adventnet.iam.xss.XSSUtil;
import com.fasterxml.jackson.core.json.JsonReadFeature;
import com.zoho.conf.Configuration;
import com.zoho.security.SFCorePlugin;
import com.zoho.security.api.wrapper.PatternMatcherWrapper;
import com.zoho.security.apiimpact.APIImpactProvider;
import com.zoho.security.cache.CacheConfiguration;
import com.zoho.security.cache.CacheConstants;
import com.zoho.security.cache.RedisCacheAPI;
import com.zoho.security.eventfw.EventDataProcessor;
import com.zoho.security.eventfwimpl.ZSecZohoLogsImplProvider;
import com.zoho.security.rule.ExceptionRule;
import com.zoho.security.validator.url.URLValidatorRule;
import com.zoho.security.validator.zip.ZipSanitizerRule;
import com.zoho.security.wafng.AgentToWAFNGConvertor;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.api.ma.AntiMalwareClientProvider;
import com.zoho.waf.api.ma.zohomalware.ZohoMalwareConfiguration;
import com.zoho.waf.core.util.CoreFileUtil;
import com.zoho.waf.pii.PIIConstants.DetectionType;
import com.zoho.waf.pii.detector.PIIDetector;
import com.zoho.waf.pii.detector.PIIDetectorFactory;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.constant.AppConfigurationConstant;
import com.zoho.waf.util.containers.Tuple;
import com.zoho.waf.util.json.JSONLibrary;
import com.zoho.waf.util.json.JacksonLibrary;
import com.zoho.waf.util.json.JsonOrgLibrary;
import java.io.File;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.Proxy.Type;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.text.Normalizer.Form;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.FilterConfig;
import javax.servlet.http.HttpServletRequest;
import javax.xml.validation.Schema;
import org.apache.commons.codec.binary.Hex;
import org.apache.xerces.parsers.DOMParser;
import org.w3c.dom.Element;
import ua_parser.Parser;

public final class SecurityFilterProperties {
   public static final Map<String, SecurityFilterProperties> FILTER_INSTANCES = new HashMap<>();
   private static final Pattern MAIN_ZOHO_DOMAINS = Pattern.compile(".*\\.zoho\\.com");
   private static final String SECRET_REQ_PARAM_NAMES = "secret.request.param.names";
   private static final String SECRET_REQ_HEADER_NAMES = "secret.request.header.names";
   private static final String SECRET_RES_HEADER_NAMES = "secret.response.header.names";
   private Map<String, URLRule> urlRuleMap = new HashMap<>();
   private Map<Pattern, URLRule> urlPatternRuleMap = new LinkedHashMap<>();
   private Map<String, URLRule> allUrlRules = new HashMap<>();
   private Map<String, XSSUtil> xssUtilMap = new HashMap<>();
   private Map<String, RegexRule> regexRuleMap = new HashMap<>();
   private static Map<String, RegexRule> commonRegexRuleMap = new HashMap<>();
   private Map<String, Pattern> contentTypes = new HashMap<>();
   private Map<String, ContentTypeRule> contentTypeRuleMap = new HashMap<>();
   private Map<String, String> contentTypesXSS = new HashMap<>();
   private Map<String, ProxyURL> proxyURLs = new HashMap<>();
   private Map<Pattern, ProxyURL> proxyURLPatterns = new LinkedHashMap<>();
   private List<ProxyURL> allProxyURLRules = new ArrayList<>();
   private String csrf_cookie_name = null;
   private String csrf_cookie_value_regex = "csrf_cookie_value";
   private Map<String, JSONTemplateRule> jsonTemplateRuleMap = new HashMap<>();
   private Map<String, TemplateRule> templateRuleMap = new HashMap<>();
   private Map<String, URLValidatorRule> urlValidatorRuleMap = new HashMap<>();
   private String csrf_param_name = null;
   private String csrf_header_name = "x-zcsrf-token";
   private String csrf_header_value_pattern = "CSRF_HEADER_VALUE_PATTERN";
   private String[] filePaths = null;
   private List<File> securityFiles = new ArrayList<>();
   private static String contextName = null;
   private boolean developmentMode = false;
   private boolean testMode = false;
   private long lastUpdatedTime = -1L;
   private String showCaptchaURL = "/showcaptcha";
   private Authenticator authProvider = null;
   private SecurityProvider provider = null;
   private static boolean useIAM = true;
   private boolean enableXSSTimeoutMatcher = false;
   private static Pattern trustedIPPattern = null;
   private Properties properties = new Properties();
   public static final Logger logger = Logger.getLogger(SecurityFilterProperties.class.getName());
   private static List<Proxy> proxy = null;
   private static List<String> proxyHostList = null;
   private static String proxyPortAsStr = null;
   static int proxyPort = -1;
   private static String proxyUserName = null;
   private static String proxyPassword = null;
   private static boolean proxyEnabled = false;
   private boolean isCSPReportURIEnabled = true;
   private String cspReportURI = null;
   static List<String> proxyHostAddressList = null;
   private ParameterRule extraParamRule = null;
   private ParameterRule extraJSONKeyRule = null;
   private boolean allowEmptyValue = true;
   private boolean allowInvalidValue = true;
   private boolean setCSRFCookie = true;
   private boolean setCSRFCookieHttpOnly = false;
   private String responseEncoding = null;
   private String requestEncoding = "UTF-8";
   private boolean ignoreTrailingSlash = false;
   private List<String> ignoreURIPrefixList = null;
   private boolean ignorePrefixForWafURLOnly = false;
   private boolean enableXSSFilterLog = false;
   private int maxLogSize = -1;
   private boolean enableXSSPatternDetect = false;
   private boolean disableXSSPatternDetectForFilter = false;
   private AntivirusConfiguration avConfig = null;
   private AntiMalwareClientProvider antiMalwareClientProvider = null;
   private AntivirusConfiguration avRemoteConfig = null;
   private boolean disableAPIServiceTicket = false;
   private boolean isTrustedScriptEnabled = false;
   private int uploadFileRuleReadTimeOut = 10000;
   private int uploadFileRuleConnectionTimeOut = 10000;
   private boolean ignoreEmptyFile = true;
   private Hex hexCodec = new Hex();
   private static PrivateKey iscPrivateKey = null;
   private static String signatureVerificationAlgorithm = "MD5withRSA";
   private static String signatureGenerationAlgorithm = "MD5withRSA";
   private long iscSignatureExpiryTime = 600000L;
   private boolean enableReadOnlyMode = false;
   private boolean enableResponseSendError = true;
   private static List<String> requestMethod = new ArrayList<>(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
   private boolean disableAuthCSRF = false;
   private boolean enableCSRFMigration = false;
   private static String serviceName = null;
   private boolean enableRequestOptions = false;
   ActionRule.CORSConfigType corsConfigType = ActionRule.CORSConfigType.NONE;
   private boolean maskSecretParamLogging = true;
   private static int proxyConnectTimeOut = 5000;
   private static int proxyReadTimeOut = 60000;
   private Map<String, Integer> allowedUserAgentVersions = null;
   private boolean disableGetApiCSRFCheck = false;
   private Map<String, ParameterRule> overrideAllowedDefaultParams;
   private Map<String, List<ParameterRule>> paramGroupRuleMap = new HashMap<>();
   private Map<String, List<ParameterRule>> jsonKeyGroupRuleMap = new HashMap<>();
   private Map<String, List<OrCriteriaRule>> paramGroupCriteriaRuleMap;
   private Map<String, List<OrCriteriaRule>> jsonKeyGroupCriteriaRuleMap;
   private Map<String, Map<String, ResponseHeaderRule>> safeResponseHeadersMap = new HashMap<>();
   private Map<String, ResponseHeaderRule> defaultResponseHeaderMap = new HashMap<>();
   private List<String> defaultDisableSafeHeaders = new ArrayList<>();
   private Map<String, HeaderRule> defaultRequestHeadersRuleWithStrictName = new HashMap<>();
   private Map<String, HeaderRule> defaultRequestHeadersRuleWithRegexName = new HashMap<>();
   private List<String> defaultSecretRequestHeaderNames = new ArrayList<>();
   private CookieRequestHeaderRule defaultCookieRule;
   private Map<String, HeaderRule> internalRequestHeadersWithStrictName = new HashMap<>();
   private CookieRequestHeaderRule internalCookieRule;
   private List<String> internalSecretRequestHeaderNames = new ArrayList<>();
   private List<ParameterRule> partialMaskingInternalReqHeaderRules = new ArrayList<>();
   private SecurityFilterProperties.RequestHeaderValidationMode reqHeaderValidationMode = SecurityFilterProperties.RequestHeaderValidationMode.DISABLE;
   private SecurityFilterProperties.RequestHeaderValidationMode internalReqHeaderValidationMode = SecurityFilterProperties.RequestHeaderValidationMode.ENFORCEMENT;
   private List<BlacklistRule> blacklistedRequestHeaderRules;
   private UserAgentRequestHeaderRule defaultUserAgentRule = null;
   private String contentTypeDetection = "mimeutil";
   private boolean enableTikaFileContentAndNameBasedDetection;
   private Map<String, Schema> xmlSchemaMap = new HashMap<>();
   private Map<String, Collection<XSDElementRule>> xmlSchemaFilterElementsMap = new HashMap<>();
   private boolean disablePutMinoccurCheck = false;
   private Map<String, XMLSchemaRule> xmlSchemaRuleMap = null;
   private boolean logResponse = false;
   private Pattern excludedURLsInLogResponse = null;
   private String labelStr = null;
   private HashMap<String, String> defaultLabelMap = null;
   private boolean disablePathParamURIDecodingCheck = false;
   private boolean blockReqOnQuerystringDecodingFail = false;
   private boolean enableXHTTPMethodOverrideOption = false;
   private boolean enableFileRuleOverrideOption = false;
   private int[] captchaImageDimensions;
   private boolean pushError = false;
   private long accessInfoExpiryScheduleInterval = -1L;
   private long lockInfoExpiryScheduleInterval = -1L;
   private boolean enableLockInfoCache = false;
   private double scaleFactorLockInfoBlock = 0.0;
   private boolean startLiveWindowCleanerScheduler;
   private boolean blockRequestOnDosCacheException;
   private int redisCacheUpdateTimeFactor = 10;
   private int redisCacheUpdateCountFactor = 10;
   private long redisCacheUpdateTimeInMillis = -1L;
   private long redisCacheUpdateCountLimit = -1L;
   private int initialThresholdPercent = 50;
   private int secondaryThresholdPercent = 80;
   private boolean handleErrorPageHip = false;
   private boolean handleErrorPageJsonResponse = false;
   private static int patternMatcherTimeOutInMillis = 60000;
   private static int patternMatcherMaxIterationCount = -1;
   private static PatternMatcherWrapper.PatternMatcherMode patternMatcherMode = PatternMatcherWrapper.PatternMatcherMode.ERROR;
   private float xmlSchemaVersion = 1.0F;
   private boolean xsd11CtaFullXpathChecking = false;
   private SecurityFilterProperties.DispatcherValidationMode reqDispValidationMode = SecurityFilterProperties.DispatcherValidationMode.LEARNING;
   private Form normalizationForm = Form.NFC;
   private boolean isNormalizationEnabled = false;
   private static boolean usingIAMImpl;
   private boolean addURLParamFrameoriginToRedirectURL = false;
   private SecurityFilterProperties.FollowServletStdMode followServletStdForUrlPath = SecurityFilterProperties.FollowServletStdMode.LOGGING;
   private final TempFileUploadDirMonitoring tempFileUploadDirMonitoring = new TempFileUploadDirMonitoring(true, 2147483648L, 900000L);
   private static final long METRICS_SCHEDULE_TIME_INTERVAL_MILLIS = 600000L;
   private final DbCacheMetricsMonitoring dbCacheMetricsMonitoring = new DbCacheMetricsMonitoring(true, 600000L, this);
   private Map<String, ExceptionRule> exceptionRuleMap = new HashMap<>();
   private Map<String, EncryptionProtectionRule> encryptionProtectionRuleMap = null;
   private boolean disableCORSCheckForBrowserExtensionReq = false;
   private boolean fileUploadAfterAuthentication = false;
   private boolean setGlobalDocumentBuilderFactory = false;
   private String deskDomain = null;
   private String jsonAPIValidationTemplateConfFiles = null;
   private boolean enableNewThrottle = false;
   private int maxPartHeaderSize = -1;
   private SecurityFilterProperties.JsonParserType jsonParserType = SecurityFilterProperties.JsonParserType.JACKSON;
   private List<JsonReadFeature> enabledJacksonReadFeatures = null;
   static JSONLibrary jsonLibrary = null;
   private Map<String, MetadataRemovalPolicy> metadataRemovalPolicyMap = null;
   boolean isThrowExForInternalValidation = SecurityFilterProperties.RequestHeaderValidationMode.ENFORCEMENT == this.internalReqHeaderValidationMode
      || SecurityFilterProperties.RequestHeaderValidationMode.LEARNING == this.internalReqHeaderValidationMode;
   private boolean enablePatchMethodMinOccurCheck = true;
   private List<String> blockedMethods = new ArrayList<>(Arrays.asList("CONNECT", "TRACE"));
   List<String> allowedServicesViaProxy = null;
   private boolean proxyURLValidationStatus = true;
   private String loginPage = null;
   private boolean enableAppSense = true;
   private static List<String> defaultConfigFiles = Arrays.asList(
      "security-appfirewallproperties.xml",
      "security-safeheaders.xml",
      "security-privatekey.xml",
      "security-antivirus.xml",
      "security-development.xml",
      "security-content-types.xml",
      "security-default-rules.xml"
   );
   private List<SFCorePlugin> plugins = null;
   private Map<String, List<CacheConfiguration>> cacheConfigurationMap = null;
   private Map<Tuple<String, String>, List<CacheConfiguration>> poolNamevsCacheConfigShardMap = null;
   private CacheConfiguration captchaCache;
   private boolean disableServiceURLThrottles;
   private boolean convertServiceUrlRollingThrottlesIntoAppserver;
   private boolean convertServiceScopeThrottlesIntoAppserverScope;
   private boolean dbCacheForServiceScopeThrottles;
   private boolean isSetAPIRateLimitResponseHeader = false;
   private boolean disableOldThrottleConfig;
   private boolean allowImportURLRedirect = false;
   private List<SecurityFilterProperties.JSON_INVALID_VALUE_TYPE> json_Invalid_Values_List = Arrays.asList(
      SecurityFilterProperties.JSON_INVALID_VALUE_TYPE.EMPTYSTRING, SecurityFilterProperties.JSON_INVALID_VALUE_TYPE.JSONNULL
   );
   private boolean ignoreExtraParam = false;
   private boolean ignoreJSONExtraKey = false;
   private boolean enableSecretParamLoggingMask = false;
   private boolean enableHSTS = false;
   private boolean enableHSTSRedirection = false;
   private Object sasConfigProviderClass = null;
   private boolean allowProxyURLRedirect = true;
   private int urlRedirectMaxLimit = 5;
   private boolean enablePostMethodRedirect = false;
   private String[] hstsAlloweddomains = null;
   private List<String> secretRequestParamNames = new ArrayList<>(
      Arrays.asList(
         "password", "passwd", "ticket", "token", "authtoken", "iscsignature", "credit_card_number", "credit_card_no", "cvv", "creditcard", "debitcard"
      )
   );
   private List<String> secretRequestHeaderNames = new ArrayList<>(AppConfigurationConstant.API_HTTP_REQUEST_HEADER_SECRETNAMES_DV);
   private List<String> secretResponseHeaderNames = null;
   private boolean enableReqInfoFileHash = true;
   private String reqInfoFileHashAlgorithm = "MD5";
   private boolean logInputStream = false;
   private boolean maskExtraParam = false;
   private boolean maskIgnoreExtraParam = false;
   private int dynamicParamsMaxOccurrenceLimit = 5;
   private boolean isEnforcementMode = false;
   private boolean isLearningMode = false;
   private Map<String, ZipSanitizerRule> zipSanitizerRuleMap = new HashMap<>();
   private SecurityFilterProperties.InputStreamValidationMode inputStreamValidationMode;
   protected Map<ThrottlesRule.Windows, List<ThrottlesRule>> commonThrottlesRuleMap = null;
   private boolean trimEnabled = false;
   private boolean maskAllParamValuesOnError = false;
   private boolean enableIndividualOccurrenceCheckForDynamicParams = false;
   private boolean enableMinOccurrenceCheckForEmptyJsonObject = false;
   private boolean enablePiiDetector = false;
   private PIIDetectorRule piiDetectorRule = null;
   private static PIIDetector piiDetector = null;
   private static PrivateKey interDCPrivateKey = null;
   private static final String CURRENT_DC_LOCATION = "current.dc.location";
   static String currentDCLocation = null;
   private static boolean disableRedisInstrumentation;
   private SecurityFilterProperties.ErrorPageValidationMode errorPageValidationMode = SecurityFilterProperties.ErrorPageValidationMode.LOGGING;
   private HttpCookie.SAMESITE csrfCookieSamesiteMode = HttpCookie.SAMESITE.NONE;
   private boolean enableCSRFSamesiteStrictTmpcookie = true;
   private Set<String> requiredCachePoolNames;
   static final String WAF = "WAF";
   private static String tempDirectory = System.getProperty("java.io.tmpdir");
   private static final String WAF_TEMP_DIR_NAME = "waf_fileupload";
   private boolean allowCSRFParamInQS = false;
   private boolean enableRequestURINormalization = false;
   private boolean enableHostOverride = false;
   private String forwardedHostHeaderName = "LB_FORWARDED_HOST";
   private List<String> allowedForwardedHosts;
   boolean blockTorIPAccess = false;
   boolean taskToBeScheduledToFetchBlacklistIP = false;
   private static String zohoSecurityServerHost = "http://appsense";
   private int maxLenForParamValInAppLog = -1;
   private WAFAgentProxy agentProxy;
   private APIImpactProvider apiImpactProvider;
   private boolean enableFullPayloadEncryption = false;
   private boolean enableRequestPayloadEncryption = false;
   private boolean enableResponsePayloadEncryption = false;
   private boolean enablePayloadEncryptionKeyTimeout = false;
   private boolean disablePayloadEncryptionQuerystringDecryption = false;
   private int payloadEncryptionKeyTimeOutInMillis = 600000;
   private boolean setPayloadEncryptionCookie = true;
   private PayloadEncryptionKeyManager payloadEncryptionKeyManager;
   private SecurityFilterProperties.WebhookURLValidationMode webhookUrlValidationMode = SecurityFilterProperties.WebhookURLValidationMode.FILTER;
   private static boolean enableJwtSystemAuthTokenGeneration = false;
   private static boolean enableJwtSystemAuthTokenVerification = false;
   private String zohoSecurityPortalId = "zoho";
   private static final String XFRAME_HEADER_NAME = "X-Frame-Options";

   public SecurityFilterProperties() {
   }

   public SecurityFilterProperties(FilterConfig filterConfig) throws Exception {
      String fullContextPath = filterConfig.getServletContext().getRealPath("");
      synchronized (fullContextPath) {
         if ("true".equalsIgnoreCase(filterConfig.getInitParameter("development.mode"))) {
            this.developmentMode = true;
         }

         if ("true".equalsIgnoreCase(filterConfig.getInitParameter("test.mode"))) {
            this.testMode = true;
         }

         String filePath = filterConfig.getInitParameter("config-file");
         String webInfPath = filterConfig.getServletContext().getRealPath("/WEB-INF");
         if (!webInfPath.endsWith(File.separator)) {
            webInfPath = webInfPath + File.separator;
         }

         this.addCommonSecurityConfigurationFiles();
         if (filePath != null) {
            this.filePaths = filePath.split(",");

            for (String fileStr : this.filePaths) {
               File file = new File(webInfPath + fileStr.trim());
               if (file.isDirectory()) {
                  for (File childfile : file.listFiles()) {
                     if (childfile.isFile() && "security-development.xml".equals(childfile.getName())) {
                        throw new RuntimeException(
                           "The file 'security-development.xml' shouldn't exist in '/WEB-INF' directory. It will be loaded automatically from the 'conf' directory when the 'development.mode' is true. "
                        );
                     }

                     if (childfile.isFile()
                        && !this.securityFiles.contains(childfile)
                        && childfile.getName().startsWith("security")
                        && childfile.getName().endsWith(".xml")) {
                        this.securityFiles.add(childfile);
                     }
                  }
               } else {
                  if ("security-development.xml".equals(file.getName())) {
                     throw new RuntimeException(
                        "The file 'security-development.xml' shouldn't exist in '/WEB-INF' directory. It will be loaded automatically from the 'conf' directory when the 'development.mode' is true. "
                     );
                  }

                  validateFileName(file.getName(), "security", ".xml");
                  this.securityFiles.add(file);
               }
            }

            for (File file : this.securityFiles) {
               logger.log(Level.INFO, "Loading security-conf file : {0}", file.getName());
               RuleSetParser.initSecurityRules(this, file);
            }

            this.createFileUploadDirectory();
            if (this.csrf_cookie_name == null || this.csrf_param_name == null) {
               throw new RuntimeException(
                  "Invalid security configuration :: Security property \"csrf.cookie.name\" & \"csrf.param.name\" both should be configured"
               );
            }

            String schemaPath = filterConfig.getInitParameter("schema-file");
            if (SecurityUtil.isValid(schemaPath)) {
               List<File> schemaFiles = new ArrayList<>();
               String[] schemaPaths = schemaPath.split(",");

               for (String schema : schemaPaths) {
                  File schemaFile = new File(webInfPath + schema.trim());
                  if (schemaFile.isDirectory()) {
                     for (File childSchemaFile : schemaFile.listFiles()) {
                        if (childSchemaFile.isFile()
                           && !schemaFiles.contains(childSchemaFile)
                           && childSchemaFile.getName().startsWith("schema")
                           && childSchemaFile.getName().endsWith(".xsd")) {
                           schemaFiles.add(childSchemaFile);
                        }
                     }
                  } else {
                     validateFileName(schemaFile.getName(), "schema", ".xsd");
                     schemaFiles.add(schemaFile);
                  }
               }

               for (File schemaFile : schemaFiles) {
                  XMLSchemaRule.initialiseXMLSchema(this, schemaFile);
               }
            }

            this.loadAuthProviderClass();
         }

         this.loadSASConfigurations();
         this.initAccountsandInlineSecurityRules();
         this.validateOverrideAllowedDefaultParamConfigurations();
         this.loadRunTimeCacheConfigurations();
         this.checkRequiredCacheConfigured();
         this.validateCacheConfigurations();
         this.initInlineVariables();
         this.lastUpdatedTime = System.currentTimeMillis();
         this.postProcess();
         contextName = SecurityUtil.getContextName(fullContextPath);
         this.initWAFControlConfigurations();
         this.initWAFNGConfigurations(webInfPath);
      }
   }

   private void initWAFNGConfigurations(String webInfPath) {
      if (this.jsonAPIValidationTemplateConfFiles != null) {
         List<File> jsonAPIValidationConfFiles = new ArrayList<>();
         String[] jsonAPIValidationConfigurationFilePaths = this.jsonAPIValidationTemplateConfFiles.split(",");

         for (String fileStr : jsonAPIValidationConfigurationFilePaths) {
            File file = new File(webInfPath + fileStr.trim());
            if (file.isDirectory()) {
               for (File childfile : file.listFiles()) {
                  if (childfile.isFile()
                     && !jsonAPIValidationConfFiles.contains(childfile)
                     && childfile.getName().startsWith("security")
                     && childfile.getName().endsWith(".xml")) {
                     jsonAPIValidationConfFiles.add(childfile);
                  }
               }
            } else {
               validateFileName(file.getName(), "security", ".xml");
               jsonAPIValidationConfFiles.add(file);
            }
         }

         AgentToWAFNGConvertor con = new AgentToWAFNGConvertor(this, jsonAPIValidationConfFiles);
         con.initConfigurations();
      }
   }

   private void initWAFControlConfigurations() throws Exception {
      this.setAppendSupportedProperties("secret.request.param.names", this.secretRequestParamNames);
      this.setAppendSupportedProperties("secret.request.header.names", this.secretRequestHeaderNames);
      this.setAppendSupportedProperties("secret.response.header.names", this.secretResponseHeaderNames);
   }

   private void setAppendSupportedProperties(String propertyName, List<String> valueList) {
      if (this.properties.containsKey(propertyName)) {
         String values = SecurityUtil.getValuefromList(valueList);
         this.properties.setProperty(propertyName, values);
      }
   }

   private void validateOverrideAllowedDefaultParamConfigurations() {
      if (this.overrideAllowedDefaultParams != null) {
         for (String paramName : SecurityRequestWrapper.getDefaultParameters().keySet()) {
            if (this.overrideAllowedDefaultParams.containsKey(paramName)) {
               throw new RuntimeException(
                  "Invalid Configuration :: Param : '" + paramName + "' is already configured as defaultparam so it is not allowed to override"
               );
            }
         }
      }
   }

   private void createFileUploadDirectory() {
      if (!SecurityUtil.isValid(tempDirectory)) {
         throw new RuntimeException("System property \"java.io.tmpdir\" is null");
      } else {
         File tmpDir = new File(tempDirectory);
         if (!tmpDir.mkdirs() && !tmpDir.isDirectory()) {
            throw new RuntimeException("Failed to create temp directory :" + tempDirectory);
         } else {
            File fileUploadDir = new File(tempDirectory, "waf_fileupload");
            if (!fileUploadDir.mkdir() && !fileUploadDir.isDirectory()) {
               throw new RuntimeException("Failed to create file upload directory \"waf_fileupload\" under temporary directory \"" + tempDirectory + "\"");
            }
         }
      }
   }

   public static File getTemporaryDir() {
      File tempDir = new File(tempDirectory);
      if (!tempDir.exists()) {
         tempDir.mkdirs();
      }

      return tempDir;
   }

   static File getTempFileUploadDir() {
      File fileUploadDir = new File(tempDirectory, "waf_fileupload");
      if (!fileUploadDir.exists()) {
         fileUploadDir.mkdirs();
      }

      return fileUploadDir;
   }

   void loadSASConfigurations() {
      this.loadConfigurationProviderClass();
      if (this.sasConfigProviderClass != null) {
         String iscPrivatekey = Configuration.getString("internalrequest.privatekey");
         if (SecurityUtil.isValid(iscPrivatekey)) {
            logger.log(Level.FINE, "ISC private key loaded from SAS configuration");
            iscPrivateKey = this.getPrivateKeyInstance(iscPrivatekey, SecurityUtil.SystemAuthType.ISC);
         }

         String dcPrivatekey = Configuration.getString("interdc.privatekey");
         if (SecurityUtil.isValid(dcPrivatekey)) {
            logger.log(Level.FINE, "Inter DC private key loaded from SAS configuration");
            interDCPrivateKey = this.getPrivateKeyInstance(dcPrivatekey, SecurityUtil.SystemAuthType.INTERDC);
            setCurrentDCLocation(Configuration.getString("current.dc.location"));
         }

         String signAlgorithm = Configuration.getString("signature.generation.algorithm");
         if (SecurityUtil.isValid(signAlgorithm)) {
            logger.log(Level.FINE, "Signature Generation algorithm loaded from SAS configuration");
            signatureGenerationAlgorithm = signAlgorithm;
         }

         String verifyAlgorithm = Configuration.getString("signature.verification.algorithm");
         if (SecurityUtil.isValid(verifyAlgorithm)) {
            logger.log(Level.FINE, "Signature Verification algorithm loaded from SAS configuration");
            signatureVerificationAlgorithm = verifyAlgorithm;
         }

         String iamServiceName = Configuration.getString("zcp.iam");
         if (SecurityUtil.isValid(iamServiceName)) {
            logger.log(Level.FINE, "IAM Service Name loaded from SAS configuration");
            if (!SecurityUtil.isValid(serviceName)) {
               serviceName = iamServiceName;
            } else if (!serviceName.equalsIgnoreCase(iamServiceName)) {
               logger.log(
                  Level.WARNING,
                  "Service Name Mismatch, Security XML service name: {0} and SAS configuration service name: {1} do not match",
                  new Object[]{serviceName, iamServiceName}
               );
            }
         }

         proxyEnabled = Configuration.getBoolean("enable.waf.http.proxy");
         if (proxyEnabled) {
            proxyHostList = new ArrayList<>();
            String proxyHostPrimary = Configuration.getString("waf.http.proxy.host.primary");
            if (SecurityUtil.isValid(proxyHostPrimary)) {
               proxyHostList.add(proxyHostPrimary);
               String proxyHostSecondary = Configuration.getString("waf.http.proxy.host.secondary");
               if (SecurityUtil.isValid(proxyHostSecondary)) {
                  proxyHostList.add(proxyHostSecondary);
               }
            } else {
               proxyHostList.add("external-proxy");
               proxyHostList.add("external-proxy-dr");
            }

            String port = Configuration.getString("waf.http.proxy.port");
            proxyPortAsStr = SecurityUtil.isValid(port) ? port : "3128";

            try {
               proxyPort = Integer.parseInt(proxyPortAsStr);
               proxyUserName = Configuration.getString("zcp.external.proxy.username");
               if (SecurityUtil.isValid(proxyUserName)) {
                  proxyPassword = Configuration.getString("zcp.external.proxy.password");
               } else {
                  proxyUserName = Configuration.getString("waf.http.proxy.username");
                  if (SecurityUtil.isValid(proxyUserName)) {
                     String encryptedPassword = Configuration.getString("waf.http.proxy.password");
                     proxyPassword = com.adventnet.sas.provisioning.Configuration.checkAndDecrypt(encryptedPassword);
                  }
               }

               initializeProxy();
            } catch (Exception var11) {
               logger.log(Level.SEVERE, "Error in iniatialising http proxy from sas configuration : {0}", var11.getMessage());
               throw new RuntimeException("Invalid proxy configuration");
            }
         }

         String serverUrlConfig = Configuration.getString("zoho.security.control.server.url");
         if (SecurityUtil.isValid(serverUrlConfig)) {
            logger.log(Level.INFO, "Zoho Security Server URL loaded from SAS configuration");
            zohoSecurityServerHost = serverUrlConfig;
         }

         String newServerUrlConfig = Configuration.getString("zoho.security.control.server.url_new");
         if (SecurityUtil.isValid(newServerUrlConfig)) {
            logger.log(Level.INFO, "New Zoho Security Control Server URL loaded from SAS configuration");
            zohoSecurityServerHost = newServerUrlConfig;
         }

         String hostOverrideEnabled = Configuration.getString("enable.host.override");
         if (SecurityUtil.isValid(hostOverrideEnabled)) {
            logger.log(Level.FINE, "Host override enable/disable loaded from SAS configuration");
            this.enableHostOverride = Boolean.parseBoolean(hostOverrideEnabled);
            if (this.enableHostOverride) {
               String forwardedHostHeader = Configuration.getString("forwarded.host.header.name");
               if (SecurityUtil.isValid(forwardedHostHeader)) {
                  logger.log(Level.FINE, "Forwarded Host header name loaded from SAS configuration");
                  this.forwardedHostHeaderName = forwardedHostHeader;
               }

               String forwardedHostAllowedDomains = Configuration.getString("forwarded.host.allowed.domains");
               logger.log(Level.FINE, "Forwarded Host Allowed Domains loaded from SAS configuration");
               this.addAllowedForwardedHosts(forwardedHostAllowedDomains);
            }
         }

         String cspReportURIEnabled = Configuration.getString("enable.csp.reporturi");
         if (SecurityUtil.isValid(cspReportURIEnabled)) {
            logger.log(Level.FINE, "CSP ReportURI enable/disable loaded from SAS configuration");
            this.isCSPReportURIEnabled = Boolean.parseBoolean(cspReportURIEnabled);
         }

         String cspReportURI = Configuration.getString("csp.reporturi");
         if (SecurityUtil.isValid(cspReportURI)) {
            logger.log(Level.FINE, "CSP ReportURI value loaded from SAS configuration");
            this.cspReportURI = cspReportURI;
         }
      }
   }

   private static void initializeProxy() {
      proxy = new ArrayList<>();

      for (String proxyHost : proxyHostList) {
         proxy.add(new Proxy(Type.HTTP, new InetSocketAddress(proxyHost, proxyPort)));
      }

      java.net.Authenticator.setDefault(new SecurityUtil.ProxyAuthenticator(proxyUserName, proxyPassword));
   }

   private PrivateKey getPrivateKeyInstance(String privateKeyStr, SecurityUtil.SystemAuthType authType) {
      try {
         if (privateKeyStr != null) {
            byte[] privateKeyBytes = (byte[])this.hexCodec.decode(privateKeyStr);
            return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(privateKeyBytes));
         } else {
            return null;
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Initializing \"{0}\" PriVateKey {1}", new Object[]{authType.getValue(), var4});
         throw new RuntimeException("Error Initializing '" + authType.getValue() + "' PriVateKey :" + var4.getMessage());
      }
   }

   private static void setCurrentDCLocation(String dcLocation) {
      if (!SecurityUtil.isValid(dcLocation)) {
         if (!SecurityUtil.isValid(Configuration.getString("region.name"))) {
            throw new RuntimeException("Invalid InterDC property configuration :: Current DC Location '" + dcLocation + "' is not valid");
         }

         dcLocation = Configuration.getString("region.name");
      }

      currentDCLocation = dcLocation;
   }

   private void postProcess() throws Exception {
      if (this.properties.containsKey("zohosecurity.plugin")) {
         String[] plugins = this.properties.getProperty("zohosecurity.plugin").split(",");
         List<String> initialized = new ArrayList<>();

         for (String plugin : plugins) {
            if (!initialized.contains(plugin)) {
               ClassLoader cl = Thread.currentThread().getContextClassLoader();
               SFCorePlugin pluginImpl = (SFCorePlugin)cl.loadClass(plugin).newInstance();
               pluginImpl.initRules(this);
               this.addPlugin(pluginImpl);
               initialized.add(plugin);
            } else {
               logger.log(Level.WARNING, "Ignoring the Implementation class which is already loaded. Class Name : {0}.", plugin);
            }
         }
      }
   }

   void loadAuthProviderClass() throws Exception {
      if (this.authProvider == null) {
         String authProviderClass = null;
         if (this.properties.containsKey("com.adventnet.iam.authentication.provider")) {
            authProviderClass = this.properties.getProperty("com.adventnet.iam.authentication.provider", null);
         }

         if (authProviderClass == null && useIAM) {
            authProviderClass = "com.adventnet.iam.filter.AuthenticationProviderImpl";
         }

         if (authProviderClass != null) {
            ClassLoader cl = Thread.currentThread().getContextClassLoader();
            this.authProvider = (Authenticator)cl.loadClass(authProviderClass).newInstance();
            this.addAuthCommonConfigurationFiles();
         }

         if (this.authProvider != null
            && (
               authProviderClass.equals("com.adventnet.iam.filter.AuthenticationProviderImpl")
                  || authProviderClass.equals("com.adventnet.iam.filter.ZMAuthenticationProviderImpl")
            )) {
            usingIAMImpl = true;
         }
      }
   }

   void loadConfigurationProviderClass() {
      ClassLoader cl = Thread.currentThread().getContextClassLoader();
      String ceClassName = "com.zoho.conf.Configuration";

      try {
         this.sasConfigProviderClass = cl.loadClass(ceClassName);
         logger.log(Level.WARNING, "SAS Configuration Provider Class Loaded Successfully. Class Name : {0} ", new Object[]{ceClassName});
      } catch (ClassNotFoundException var4) {
         logger.log(
            Level.WARNING,
            "SAS Configuration Provider Class Not Loaded for the service {0} .isIAM : {1} , Class Name : {2} , Exception {3}",
            new Object[]{serviceName, useIAM, ceClassName, var4}
         );
      }
   }

   static void validateFileName(String fileName, String prefix, String suffix) {
      if (!fileName.startsWith(prefix) || !fileName.endsWith(suffix)) {
         logger.log(
            Level.SEVERE,
            "The name of the {1} file should starts with \"{1}\" and ends with \"{2}\". \"{0}\" is not allowed",
            new Object[]{fileName, prefix, suffix}
         );
         throw new RuntimeException(
            "The name of the " + prefix + " file should starts with \"" + prefix + "\" and ends with \"" + suffix + "\". \"" + fileName + "\" is not allowed"
         );
      }
   }

   private void addCommonSecurityConfigurationFiles() {
      String confDirPath = SecurityUtil.getSecurityConfigurationDir() + File.separator;
      logger.log(Level.INFO, "Security common configuration files loaded from conf directory :: {0}", confDirPath);

      for (String fileName : defaultConfigFiles) {
         File sfwConfFile = new File(confDirPath + fileName);
         if (("security-safeheaders.xml".equals(fileName) || "security-default-rules.xml".equals(fileName)) && !sfwConfFile.exists()) {
            throw new RuntimeException(" File " + fileName + " doesn't exist in " + confDirPath);
         }

         if (sfwConfFile.exists()
            && (!"security-privatekey.xml".equals(fileName) || iscPrivateKey == null || interDCPrivateKey == null)
            && (!"security-development.xml".equals(fileName) || this.developmentMode)) {
            this.securityFiles.add(sfwConfFile);
         }
      }

      File userAgentRegexFile = new File(confDirPath + "regexes.yaml");
      if (!userAgentRegexFile.exists()) {
         throw new RuntimeException("File \"regexes.yaml\" doesnot exist at " + confDirPath + " it must be fetched from the security conf location ");
      } else {
         EventDataProcessor.initDefaultConfig();
         File eventConfigCustomFile = new File(confDirPath + "zsec-events.xml");
         if (eventConfigCustomFile.exists()) {
            try {
               logger.log(
                  Level.INFO,
                  "EventFramework -  custom configuration file \"{0}\" loaded from conf directory :: {1}",
                  new Object[]{"zsec-events.xml", confDirPath}
               );
               EventDataProcessor.init(eventConfigCustomFile);
            } catch (Exception var5) {
               throw new RuntimeException("Exception occured while loading eventFramework custom configuration " + var5.getMessage());
            }
         }
      }
   }

   protected void addURLRule(String url, URLRule urlRule) {
      if (urlRule.isURLInRegex()) {
         this.urlPatternRuleMap.put(Pattern.compile(url), urlRule);
      } else {
         this.urlRuleMap.put(url, urlRule);
      }
   }

   public String getCSRFCookieName() {
      return this.csrf_cookie_name;
   }

   public String getCSRFParamName() {
      return this.csrf_param_name;
   }

   public Properties getSecurityProperties() {
      return this.properties;
   }

   public SecurityProvider getSecurityProvider() {
      return this.provider;
   }

   public void initSecurityProperties() throws Exception {
      String secProviderClass = this.properties.getProperty("com.adventnet.iam.security.provider");
      if (secProviderClass != null) {
         ClassLoader cl = Thread.currentThread().getContextClassLoader();
         this.provider = (SecurityProvider)cl.loadClass(secProviderClass).newInstance();
         this.provider.init(new DefaultSecurityProvider());
         this.addProperties(this.provider.getWAFProperties());
      } else if (this.provider == null) {
         this.provider = new DefaultSecurityProvider();
      }

      if (this.properties.containsKey("service.name")) {
         serviceName = this.properties.getProperty("service.name");
      }

      if (this.properties.containsKey("csrf.cookie.name")) {
         this.csrf_cookie_name = this.properties.getProperty("csrf.cookie.name");
      }

      if (this.properties.containsKey("csrf.param.name")) {
         this.csrf_param_name = this.properties.getProperty("csrf.param.name");
      }

      if (this.properties.containsKey("error.label")) {
         this.labelStr = this.properties.getProperty("error.label");
         if (SecurityUtil.isValid(this.labelStr) && this.defaultLabelMap == null) {
            this.defaultLabelMap = new HashMap<>();
            SecurityUtil.addToLabelMap(this.defaultLabelMap, this.labelStr, null);
         }
      }

      if (this.properties.containsKey("captcha.url")) {
         this.showCaptchaURL = this.properties.getProperty("captcha.url");
      }

      if (this.properties.containsKey("com.adventnet.iam.secretkey")) {
         System.setProperty("com.adventnet.iam.secretkey", this.properties.getProperty("com.adventnet.iam.secretkey"));
      }

      if (this.properties.containsKey("use.iam")) {
         useIAM = "true".equals(this.properties.getProperty("use.iam"));
      }

      if (this.properties.containsKey("xss.enable.timeoutmatcher")) {
         this.enableXSSTimeoutMatcher = "true".equals(this.properties.getProperty("xss.enable.timeoutmatcher"));
      }

      if (this.enableXSSTimeoutMatcher && SecurityUtil.getMatcherUtil() == null) {
         int maxThreads = SecurityUtil.getInt(this.properties.getProperty("timeoutmatcher.maxthreads", "30"));
         long timeoutInMillis = SecurityUtil.getLong(this.properties.getProperty("timeoutmatcher.timeoutinmillis", "30000"));
         SecurityUtil.setMatcherUtil(new MatcherUtil(maxThreads, timeoutInMillis));
         logger.log(Level.FINE, "Initializing timeout matcher utility : MatcherUtil");
      }

      if (this.properties.containsKey("trusted.ip.pattern")) {
         trustedIPPattern = Pattern.compile(this.properties.getProperty("trusted.ip.pattern"));
      }

      ZohoMalwareConfiguration zohoMalwareConfiguration = null;
      if (this.properties.containsKey("antivirus.host")) {
         String antiVirusHost = this.properties.getProperty("antivirus.host");
         if (!this.properties.containsKey("antivirus.port")) {
            throw new RuntimeException("antivirus.port is not configured for the host :" + antiVirusHost);
         }

         int antiVirusPort = Integer.parseInt(this.properties.getProperty("antivirus.port"));
         zohoMalwareConfiguration = new ZohoMalwareConfiguration(antiVirusHost, antiVirusPort);
      }

      if (zohoMalwareConfiguration != null) {
         if (this.properties.containsKey("antivirus.numberof.persistant.connections")) {
            zohoMalwareConfiguration.setPersistantConnections(Integer.parseInt(this.properties.getProperty("antivirus.numberof.persistant.connections")));
         }

         if (this.properties.containsKey("antivirus.readtimeout")) {
            zohoMalwareConfiguration.setReadTimeOut(Integer.parseInt(this.properties.getProperty("antivirus.readtimeout")));
         }

         if (this.properties.containsKey("antivirus.connection.timeout")) {
            zohoMalwareConfiguration.setConnectionTimeOut(Integer.parseInt(this.properties.getProperty("antivirus.connection.timeout")));
         }

         if (this.properties.containsKey("is.nonpersistentscan")) {
            zohoMalwareConfiguration.setNonPersistenScan("true".equalsIgnoreCase(this.properties.getProperty("is.nonpersistentscan")));
         }

         if (this.properties.containsKey("enable.clamav.instrumentation")) {
            zohoMalwareConfiguration.setZohoMalwareInstrumentation(Boolean.parseBoolean(this.properties.getProperty("enable.clamav.instrumentation")));
         }
      }

      String icapConfig = null;
      if (this.properties.containsKey("icap.av.config")) {
         icapConfig = this.properties.getProperty("icap.av.config");
         logger.log(Level.INFO, "ICAP Vendor AV configured");
      }

      if (zohoMalwareConfiguration != null || icapConfig != null) {
         this.avConfig = AntivirusConfiguration.init(zohoMalwareConfiguration, icapConfig);
         this.antiMalwareClientProvider = this.avConfig.newAntiMalwareClientProvider();
      }

      if (this.properties.containsKey("content.type.detect.option")) {
         this.contentTypeDetection = this.properties.getProperty("content.type.detect.option");
      }

      if (this.properties.containsKey("allow.empty.value")) {
         this.allowEmptyValue = "true".equalsIgnoreCase(this.properties.getProperty("allow.empty.value"));
      }

      if (this.properties.containsKey("allow.invalid.value")) {
         this.allowInvalidValue = "true".equalsIgnoreCase(this.properties.getProperty("allow.invalid.value"));
      }

      if (this.properties.containsKey("json.invalid.list")) {
         String jsonInvalidList = this.properties.getProperty("json.invalid.list");
         if (SecurityUtil.isValid(jsonInvalidList)) {
            this.json_Invalid_Values_List = null;
            this.json_Invalid_Values_List = new ArrayList<>();

            for (String invalidToken : jsonInvalidList.split(",")) {
               this.json_Invalid_Values_List.add(SecurityFilterProperties.JSON_INVALID_VALUE_TYPE.valueOf(StringUtil.toUpperCase(invalidToken)));
            }
         }
      }

      if (this.properties.containsKey("response.encoding")) {
         this.responseEncoding = this.properties.getProperty("response.encoding");
      }

      if (this.properties.containsKey("request.encoding")) {
         String reqEncoding = this.properties.getProperty("request.encoding");
         this.requestEncoding = SecurityUtil.isValid(reqEncoding) ? reqEncoding : this.requestEncoding;
      }

      if (this.properties.containsKey("uri.ignore.prefix")) {
         String ignoreURIPrefix = this.properties.getProperty("uri.ignore.prefix");
         if (SecurityUtil.isValid(ignoreURIPrefix)) {
            this.ignoreURIPrefixList = new ArrayList<>();

            for (String prefix : ignoreURIPrefix.split(",")) {
               this.ignoreURIPrefixList.add(prefix.trim());
            }
         }
      }

      this.ignorePrefixForWafURLOnly = "true".equals(this.properties.getProperty("enable.uri.ignore.prefix.for.waf.url"));
      this.ignoreTrailingSlash = "true".equals(this.properties.getProperty("ignore.trailing.slash"));
      this.enableXSSFilterLog = "true".equals(this.properties.getProperty("enable.xssfilter.log"));
      if (this.properties.containsKey("xssfilter.log.maxsize")) {
         this.maxLogSize = Integer.parseInt(this.properties.getProperty("xssfilter.log.maxsize"));
      }

      if (SecurityUtil.isValid(this.properties.getProperty("enable.xsspattern.detect"))) {
         this.enableXSSPatternDetect = "true".equals(this.properties.getProperty("enable.xsspattern.detect"));
      }

      if (SecurityUtil.isValid(this.properties.getProperty("disable.xssfilter.patterndetect"))) {
         this.disableXSSPatternDetectForFilter = "true".equals(this.properties.getProperty("disable.xssfilter.patterndetect"));
      }

      if (XSSUtil.XSSPATTERN == null && SecurityUtil.isValid(this.properties.getProperty("xss.detect.pattern"))) {
         XSSUtil.initXSSDetectPattern(
            this.properties.getProperty("xss.detect.pattern"),
            this.properties.getProperty("xss.detect.pattern.ext"),
            this.properties.getProperty("xss.encodecheck.pattern"),
            this.properties.getProperty("xss.trimctrlchars.pattern")
         );
      }

      if (proxy == null && this.properties.containsKey("proxy.host")) {
         proxyHostList = new ArrayList<>();
         proxyHostList.add(this.properties.getProperty("proxy.host"));
         proxyPortAsStr = this.properties.getProperty("proxy.port");

         try {
            proxyPort = Integer.parseInt(proxyPortAsStr);
            if (this.properties.containsKey("proxy.username")) {
               proxyUserName = this.properties.getProperty("proxy.username");
               proxyPassword = this.properties.getProperty("proxy.password");
            }

            initializeProxy();
         } catch (Exception var16) {
            logger.log(Level.SEVERE, "Error in iniatialising proxy : {0}", (Throwable)var16);
            throw new RuntimeException("Invalid proxy configuration");
         }
      }

      this.setCSRFCookie = !"false".equals(this.properties.getProperty("set.csrf.cookie"));
      if (this.properties.containsKey("set.csrf.cookie.httponly")) {
         this.setCSRFCookieHttpOnly = "true".equalsIgnoreCase(this.properties.getProperty("set.csrf.cookie.httponly"));
      }

      if (this.properties.containsKey("enable.trusted.script")) {
         this.isTrustedScriptEnabled = "true".equals(this.properties.getProperty("enable.trusted.script"));
         if (this.isTrustedScriptEnabled) {
            XSSUtil.enableTrustedDomainScriptTags();
         }
      }

      if (this.properties.containsKey("upload.filerule.connectiontimeout")) {
         this.uploadFileRuleConnectionTimeOut = Integer.parseInt(this.properties.getProperty("upload.filerule.connectiontimeout"));
      }

      if (this.properties.containsKey("disable.put.minoccur.check")) {
         this.disablePutMinoccurCheck = "true".equalsIgnoreCase(this.properties.getProperty("disable.put.minoccur.check"));
      }

      if (this.properties.containsKey("upload.filerule.readtimeout")) {
         this.uploadFileRuleReadTimeOut = Integer.parseInt(this.properties.getProperty("upload.filerule.readtimeout"));
      }

      if (this.properties.containsKey("ignore.empty.file")) {
         this.ignoreEmptyFile = Boolean.valueOf(this.properties.getProperty("ignore.empty.file"));
      }

      if (this.properties.containsKey("disable.authcsrf")) {
         this.disableAuthCSRF = "true".equalsIgnoreCase(this.properties.getProperty("disable.authcsrf"));
      }

      if (this.properties.containsKey("csrf.migration")) {
         this.enableCSRFMigration = "true".equalsIgnoreCase(this.properties.getProperty("csrf.migration"));
      }

      if (this.disableAuthCSRF && this.enableCSRFMigration) {
         throw new RuntimeException("Cannot disable csrf migration when Authcsrf is disabled");
      } else {
         this.enableReadOnlyMode = Boolean.parseBoolean(this.properties.getProperty("readonly.mode"));
         if (this.properties.containsKey("enable.response.send.error")) {
            this.enableResponseSendError = Boolean.parseBoolean(this.properties.getProperty("enable.response.send.error"));
         }

         if (this.properties.containsKey("isc.signature.expiry.time")) {
            this.iscSignatureExpiryTime = Long.parseLong(this.properties.getProperty("isc.signature.expiry.time"));
         }

         if (this.properties.containsKey("enable.request.options")) {
            this.enableRequestOptions = "true".equalsIgnoreCase(this.properties.getProperty("enable.request.options"));
         }

         if (this.properties.containsKey("allowed.user.agents")) {
            String allowedUserAgents = this.properties.getProperty("allowed.user.agents");
            if (SecurityUtil.isValid(allowedUserAgents) && this.allowedUserAgentVersions == null) {
               this.allowedUserAgentVersions = new HashMap<>();
               String[] userAgents = allowedUserAgents.split(",");

               for (String userAgent : userAgents) {
                  String[] uaVars = userAgent.split(":");
                  if (uaVars.length != 2) {
                     logger.log(Level.SEVERE, "Invalid  allowed.user.agents  {0}", allowedUserAgents);
                     throw new RuntimeException("Error Initializing allowed.user.agents  :" + allowedUserAgents);
                  }

                  this.allowedUserAgentVersions.put(uaVars[0], Integer.parseInt(uaVars[1]));
               }
            }
         }

         if (this.properties.containsKey("mask.secret.param.logging")) {
            this.maskSecretParamLogging = "true".equalsIgnoreCase(this.properties.getProperty("mask.secret.param.logging"));
         }

         if (this.properties.containsKey("log.response")) {
            this.logResponse = "true".equalsIgnoreCase(this.properties.getProperty("log.response"));
         }

         if (this.properties.containsKey("log.push.security.exception")) {
            this.pushError = "true".equalsIgnoreCase(this.properties.getProperty("log.push.security.exception"));
         }

         if (this.properties.containsKey("exclude.urls.log.response")) {
            this.excludedURLsInLogResponse = Pattern.compile(this.properties.getProperty("exclude.urls.log.response"));
         }

         if (this.properties.containsKey("signature.verification.algorithm")) {
            signatureVerificationAlgorithm = this.properties.getProperty("signature.verification.algorithm");
         }

         if (this.properties.containsKey("internalrequest.privatekey")) {
            iscPrivateKey = this.getPrivateKeyInstance(this.properties.getProperty("internalrequest.privatekey"), SecurityUtil.SystemAuthType.ISC);
         }

         if (this.properties.containsKey("interdc.privatekey")) {
            interDCPrivateKey = this.getPrivateKeyInstance(this.properties.getProperty("interdc.privatekey"), SecurityUtil.SystemAuthType.INTERDC);
            setCurrentDCLocation(System.getProperty("current.dc.location"));
         }

         if (this.properties.containsKey("proxy.connection.timeout")) {
            proxyConnectTimeOut = Integer.parseInt(this.properties.getProperty("proxy.connection.timeout"));
         }

         if (this.properties.containsKey("proxy.read.timeout")) {
            proxyReadTimeOut = Integer.parseInt(this.properties.getProperty("proxy.read.timeout"));
         }

         if (this.properties.containsKey("disable.get.api.csrf.check")) {
            this.disableGetApiCSRFCheck = "true".equals(this.properties.getProperty("disable.get.api.csrf.check"));
         }

         if (this.properties.containsKey("allowed.http.override.methods")) {
            String httpOverrideMethod = this.properties.getProperty("allowed.http.override.methods");
            if (SecurityUtil.isValid(httpOverrideMethod)) {
               SecurityUtil.addValueToHttpMethodOverrideList(httpOverrideMethod);
            }
         }

         if (this.properties.containsKey("enable.x.http.method.override.option")) {
            this.enableXHTTPMethodOverrideOption = "true".equalsIgnoreCase(this.properties.getProperty("enable.x.http.method.override.option"));
         }

         if (this.properties.containsKey("enable.file.rule.override.option")) {
            this.enableFileRuleOverrideOption = "true".equalsIgnoreCase(this.properties.getProperty("enable.file.rule.override.option"));
         }

         if (this.properties.containsKey("disable.path.parameter.uri.decoding.check")) {
            logger.log(Level.WARNING, "*****ENABLED******** : disable.path.parameter.uri.decoding.check flag is enabled ");
            this.disablePathParamURIDecodingCheck = "true".equalsIgnoreCase(this.properties.getProperty("disable.path.parameter.uri.decoding.check"));
         }

         if (this.properties.containsKey("block.request.on.querystring.decoding.fail")) {
            this.blockReqOnQuerystringDecodingFail = "true".equalsIgnoreCase(this.properties.getProperty("block.request.on.querystring.decoding.fail"));
         }

         if (this.properties.containsKey("enable.patch.method.min.occurrence.check")) {
            this.enablePatchMethodMinOccurCheck = "true".equalsIgnoreCase(this.properties.getProperty("enable.patch.method.min.occurrence.check"));
         }

         if (this.properties.containsKey("request.header.validation.mode")) {
            try {
               this.reqHeaderValidationMode = SecurityFilterProperties.RequestHeaderValidationMode.valueOf(
                  StringUtil.toUpperCase(this.properties.getProperty("request.header.validation.mode"))
               );
               this.isEnforcementMode = SecurityFilterProperties.RequestHeaderValidationMode.ENFORCEMENT == this.reqHeaderValidationMode;
               this.isLearningMode = SecurityFilterProperties.RequestHeaderValidationMode.LEARNING == this.reqHeaderValidationMode;
            } catch (IllegalArgumentException var15) {
               logger.log(
                  Level.SEVERE, "Request header validation mode is invalid , expect one from the following ['learning','enforcement','logging','disable'] "
               );
               throw new RuntimeException("Error Initializing Request Header validation Mode :" + var15.getMessage());
            }
         }

         if (this.properties.containsKey("login.page")) {
            this.loginPage = this.properties.getProperty("login.page");
         }

         if (this.properties.containsKey("custom.request.methods") && SecurityUtil.isValid(this.properties.getProperty("custom.request.methods"))) {
            List<String> customRequestMethods = Arrays.asList(StringUtil.toUpperCase(this.properties.getProperty("custom.request.methods")).split(","));

            for (String blockedMethod : this.getBlockedMethods()) {
               if (customRequestMethods.contains(blockedMethod)) {
                  throw new RuntimeException("Invalid method '" + blockedMethod + "' in custom.request.methods property");
               }
            }

            logger.log(Level.INFO, "custom httpServletRequest method list {0} is being added ", customRequestMethods);
            requestMethod.addAll(customRequestMethods);
         }

         if (this.properties.containsKey("enable.appsense")) {
            this.enableAppSense = "true".equalsIgnoreCase(this.properties.getProperty("enable.appsense"));
            if (this.enableAppSense && !this.developmentMode) {
               ZSecZohoLogsImplProvider.setAppSenseEnabledStatus(this.enableAppSense);
            }
         }

         if (this.properties.containsKey("disable.service.url.throttles")) {
            this.disableServiceURLThrottles = "true".equals(this.properties.getProperty("disable.service.url.throttles"));
         }

         if (this.disableServiceURLThrottles && this.properties.containsKey("convert.service.url.rolling.throttles.into.appserver")) {
            this.convertServiceUrlRollingThrottlesIntoAppserver = "true"
               .equals(this.properties.getProperty("convert.service.url.rolling.throttles.into.appserver"));
         }

         if (this.properties.containsKey("convert.service.scope.throttles.into.appserver.scope")) {
            this.convertServiceScopeThrottlesIntoAppserverScope = "true"
               .equals(this.properties.getProperty("convert.service.scope.throttles.into.appserver.scope"));
         }

         this.isSetAPIRateLimitResponseHeader = "true".equals(this.properties.getProperty("set.api.rate.limit.response.header"));
         if (!this.disableOldThrottleConfig) {
            this.disableOldThrottleConfig = "true".equals(this.properties.getProperty("disable.old.throttle.config"));
         }

         if (this.properties.containsKey("dos.accessinfo.expiry.schedule.timeinterval")) {
            this.accessInfoExpiryScheduleInterval = Long.parseLong(this.properties.getProperty("dos.accessinfo.expiry.schedule.timeinterval"));
         }

         if (this.properties.containsKey("enable.dos.lockinfo.cache")) {
            this.enableLockInfoCache = Boolean.parseBoolean(this.properties.getProperty("enable.dos.lockinfo.cache"));
         }

         if (this.properties.containsKey("dos.scalefactor.lockinfo.cacheaccess.block")) {
            this.scaleFactorLockInfoBlock = SecurityUtil.getDouble(this.properties.getProperty("dos.scalefactor.lockinfo.cacheaccess.block"));
            if (this.scaleFactorLockInfoBlock < 0.0) {
               throw new RuntimeException("Invalid 'dos.scalefactor.lockinfo.cacheaccess.block' :: Value must be greater than zero (default value is zero)");
            }
         }

         if (this.properties.containsKey("dos.lockinfocache.expiry.schedule.timeinterval")) {
            this.lockInfoExpiryScheduleInterval = Long.parseLong(this.properties.getProperty("dos.lockinfocache.expiry.schedule.timeinterval"));
         }

         if (this.properties.containsKey("enable.new.throttle")) {
            this.enableNewThrottle = Boolean.parseBoolean(this.properties.getProperty("enable.new.throttle"));
         }

         if (this.properties.containsKey("dos.rediscache.update.timefactor")) {
            this.redisCacheUpdateTimeFactor = Integer.parseInt(this.properties.getProperty("dos.rediscache.update.timefactor"));
         }

         if (this.properties.containsKey("dos.rediscache.update.countfactor")) {
            this.redisCacheUpdateCountFactor = Integer.parseInt(this.properties.getProperty("dos.rediscache.update.countfactor"));
         }

         if (this.properties.containsKey("dos.rediscache.update.timeinterval")) {
            this.redisCacheUpdateTimeInMillis = Long.parseLong(this.properties.getProperty("dos.rediscache.update.timeinterval"));
         }

         if (this.properties.containsKey("dos.rediscache.update.countlimit")) {
            this.redisCacheUpdateCountLimit = Long.parseLong(this.properties.getProperty("dos.rediscache.update.countlimit"));
         }

         if (this.properties.containsKey("dos.cache.update.initial.threshold.percent")) {
            this.initialThresholdPercent = Integer.parseInt(this.properties.getProperty("dos.cache.update.initial.threshold.percent"));
         }

         if (this.properties.containsKey("dos.cache.update.secondary.threshold.percent")) {
            this.secondaryThresholdPercent = Integer.parseInt(this.properties.getProperty("dos.cache.update.secondary.threshold.percent"));
         }

         if (this.properties.containsKey("allow.import.url.redirect")) {
            this.allowImportURLRedirect = "true".equalsIgnoreCase(this.properties.getProperty("allow.import.url.redirect"));
         }

         if (this.properties.containsKey("ignore.extra.param")) {
            this.ignoreExtraParam = "true".equalsIgnoreCase(this.properties.getProperty("ignore.extra.param"));
         }

         if (this.properties.containsKey("ignore.extra.key")) {
            this.ignoreJSONExtraKey = "true".equalsIgnoreCase(this.properties.getProperty("ignore.extra.key"));
         }

         if (this.properties.containsKey("captcha.image.dimensions")) {
            String[] captchaImageSize = this.properties.getProperty("captcha.image.dimensions").split(",");
            if (captchaImageSize.length != 4) {
               throw new RuntimeException(
                  "Invalid 'captcha.image.dimensions' property configuration :: Value must contain width, height, font & wordspacing size delimited by comma, eg: 200,70,40,0"
               );
            }

            this.captchaImageDimensions = new int[4];

            for (int i = 0; i < captchaImageSize.length; i++) {
               this.captchaImageDimensions[i] = Integer.parseInt(captchaImageSize[i]);
            }
         }

         if (this.properties.containsKey("enable.secret.param.logging.mask")) {
            this.enableSecretParamLoggingMask = "true".equalsIgnoreCase(this.properties.getProperty("enable.secret.param.logging.mask"));
         }

         if (this.properties.containsKey("enable.hsts")) {
            this.enableHSTS = "true".equalsIgnoreCase(this.properties.getProperty("enable.hsts"));
            if (this.properties.containsKey("hsts.allowed.domains")) {
               String domainStr = this.properties.getProperty("hsts.allowed.domains");
               if (SecurityUtil.isValid(domainStr)) {
                  this.hstsAlloweddomains = domainStr.split(",");
               }
            }

            if (this.properties.containsKey("hsts.forceful.redirection")) {
               this.enableHSTSRedirection = "true".equalsIgnoreCase(this.properties.getProperty("hsts.forceful.redirection"));
            }
         }

         if (this.properties.containsKey("allow.proxy.url.redirect")) {
            this.allowProxyURLRedirect = "true".equalsIgnoreCase(this.properties.getProperty("allow.proxy.url.redirect"));
         }

         if (this.properties.containsKey("url.redirect.maxlimit")) {
            this.urlRedirectMaxLimit = Integer.parseInt(this.properties.getProperty("url.redirect.maxlimit"));
         }

         if (this.properties.containsKey("enable.post.method.redirect")) {
            this.enablePostMethodRedirect = "true".equalsIgnoreCase(this.properties.getProperty("enable.post.method.redirect"));
         }

         if (this.properties.containsKey("secret.request.param.names")) {
            SecurityUtil.addValueToList(this.properties.getProperty("secret.request.param.names"), this.secretRequestParamNames);
         }

         if (this.properties.containsKey("secret.request.header.names")) {
            SecurityUtil.addValueToList(this.properties.getProperty("secret.request.header.names"), this.secretRequestHeaderNames);
         }

         if (this.properties.containsKey("secret.response.header.names")) {
            if (this.secretResponseHeaderNames == null) {
               this.secretResponseHeaderNames = new ArrayList<>();
            }

            SecurityUtil.addValueToList(this.properties.getProperty("secret.response.header.names"), this.secretResponseHeaderNames);
         }

         if (this.properties.containsKey("enable.requestinfo.filehash")) {
            this.enableReqInfoFileHash = "true".equalsIgnoreCase(this.properties.getProperty("enable.requestinfo.filehash"));
         }

         if (this.properties.containsKey("requestinfo.filehash.algorithm")) {
            this.reqInfoFileHashAlgorithm = this.properties.getProperty("requestinfo.filehash.algorithm");
         }

         if (this.properties.containsKey("mask.all.paramvalues.on.error")) {
            this.maskAllParamValuesOnError = "true".equalsIgnoreCase(this.properties.getProperty("mask.all.paramvalues.on.error"));
         }

         if (this.properties.containsKey("handle.errorpage.hip")) {
            this.handleErrorPageHip = "true".equalsIgnoreCase(this.properties.getProperty("handle.errorpage.hip"));
         }

         if (this.properties.containsKey("handle.errorpage.json.response")) {
            this.handleErrorPageJsonResponse = "true".equalsIgnoreCase(this.properties.getProperty("handle.errorpage.json.response"));
         }

         if (this.properties.containsKey("log.inputstream")) {
            this.logInputStream = "true".equalsIgnoreCase(this.properties.getProperty("log.inputstream"));
         }

         if (this.properties.containsKey("mask.extra.param")) {
            this.maskExtraParam = "true".equalsIgnoreCase(this.properties.getProperty("mask.extra.param"));
         }

         if (this.properties.containsKey("mask.ignore.extra.param")) {
            this.maskIgnoreExtraParam = "true".equalsIgnoreCase(this.properties.getProperty("mask.ignore.extra.param"));
         }

         if (this.properties.containsKey("dynamic.params.max.occurrence.limit")) {
            this.dynamicParamsMaxOccurrenceLimit = Integer.parseInt(this.properties.getProperty("dynamic.params.max.occurrence.limit"));
            if (this.dynamicParamsMaxOccurrenceLimit < 0) {
               throw new RuntimeException(
                  "Invalid maxoccurrences global configuration :: 'dynamic.params.max.occurrence.limit' property value should be a positive integer value"
               );
            }
         }

         if (this.properties.containsKey("enable.pii.detector")) {
            this.enablePiiDetector = "true".equalsIgnoreCase(this.properties.getProperty("enable.pii.detector"));
         }

         if (this.properties.containsKey("pattern.matcher.timeoutinmillis")) {
            patternMatcherTimeOutInMillis = Integer.parseInt(this.properties.getProperty("pattern.matcher.timeoutinmillis"));
            if (patternMatcherTimeOutInMillis < 0) {
               throw new RuntimeException(
                  "Invalid pattern matcher timeout configuration :: 'pattern.matcher.timeoutinmillis' property value should be a positive integer value"
               );
            }
         }

         if (this.properties.containsKey("pattern.matcher.max.iterationcount")) {
            patternMatcherMaxIterationCount = Integer.parseInt(this.properties.getProperty("pattern.matcher.max.iterationcount"));
            if (patternMatcherMaxIterationCount < 0) {
               throw new RuntimeException(
                  "Invalid pattern matcher iterationcount configuration :: 'pattern.matcher.max.iterationcount' property value should be a positive integer value"
               );
            }
         }

         if (this.properties.containsKey("inputstream.validation.mode")) {
            try {
               this.inputStreamValidationMode = SecurityFilterProperties.InputStreamValidationMode.valueOf(
                  StringUtil.toUpperCase(this.properties.getProperty("inputstream.validation.mode"))
               );
            } catch (IllegalArgumentException var14) {
               logger.log(Level.SEVERE, "Inputstream validation mode is invalid,  Allowed values are : ['log','error'] ");
               throw new RuntimeException("Error Initializing inputstream validation mode :" + var14.getMessage());
            }
         }

         if (this.properties.containsKey("enable.individual.occurrence.check.for.dynamic.params")) {
            this.enableIndividualOccurrenceCheckForDynamicParams = "true"
               .equalsIgnoreCase(this.properties.getProperty("enable.individual.occurrence.check.for.dynamic.params"));
         }

         if (this.properties.containsKey("enable.min.occurrence.check.for.empty.jsonobject")) {
            this.enableMinOccurrenceCheckForEmptyJsonObject = "true".equals(this.properties.getProperty("enable.min.occurrence.check.for.empty.jsonobject"));
         }

         if (this.properties.containsKey("disable.redis.instrumentation")) {
            disableRedisInstrumentation = "true".equals(this.properties.getProperty("disable.redis.instrumentation"));
         }

         if (this.properties.containsKey("multi.av.config.provider")) {
            ClassLoader cl = Thread.currentThread().getContextClassLoader();
            if (this.antiMalwareClientProvider != null) {
               logger.log(Level.WARNING, "VendorAVProvider is overridden");
            }

            this.antiMalwareClientProvider = (AntiMalwareClientProvider)cl.loadClass(this.properties.getProperty("multi.av.config.provider")).newInstance();
         }

         if (this.properties.containsKey("enable.tika.file.content.and.name.based.detection")) {
            this.enableTikaFileContentAndNameBasedDetection = "true".equals(this.properties.getProperty("enable.tika.file.content.and.name.based.detection"));
         }

         if (this.properties.containsKey("enable.trim")) {
            this.trimEnabled = "true".equalsIgnoreCase(this.properties.getProperty("enable.trim"));
         }

         if (this.properties.containsKey("pattern.matcher.mode")) {
            try {
               patternMatcherMode = PatternMatcherWrapper.PatternMatcherMode.valueOf(
                  StringUtil.toUpperCase(this.properties.getProperty("pattern.matcher.mode"))
               );
            } catch (IllegalArgumentException var13) {
               throw new RuntimeException(
                  "Invalid pattern matcher mode configuration :: Allowed values of property 'pattern.matcher.mode' are ['logging','error','disable']"
               );
            }
         }

         if (this.properties.containsKey("error.page.validation.mode")) {
            try {
               this.errorPageValidationMode = SecurityFilterProperties.ErrorPageValidationMode.valueOf(
                  StringUtil.toUpperCase(this.properties.getProperty("error.page.validation.mode"))
               );
            } catch (IllegalArgumentException var12) {
               logger.log(Level.SEVERE, "Error Page validation mode is invalid , expect one from the following ['lo','enforcement'] ");
               throw new RuntimeException("Error Initializing Error Page validation Mode :" + var12.getMessage());
            }
         }

         if (this.properties.containsKey("csrf.cookie.samesite.mode")) {
            try {
               this.csrfCookieSamesiteMode = HttpCookie.SAMESITE.valueOf(StringUtil.toUpperCase(this.properties.getProperty("csrf.cookie.samesite.mode")));
            } catch (IllegalArgumentException var11) {
               logger.log(Level.SEVERE, "CSRF cookie samesite mode is invalid,  Allowed values are : ['Strict','Lax','None'] ");
               throw new RuntimeException("Error Initializing csrf cookie samesite attribute value :" + var11.getMessage());
            }
         }

         if (this.properties.containsKey("enable.csrf.samesite.strict.tmpcookie")) {
            this.enableCSRFSamesiteStrictTmpcookie = !"false".equalsIgnoreCase(this.properties.getProperty("enable.csrf.samesite.strict.tmpcookie"));
         }

         if (this.properties.containsKey("start.live.window.cleaner.scheduler")) {
            this.startLiveWindowCleanerScheduler = Boolean.parseBoolean(this.properties.getProperty("start.live.window.cleaner.scheduler"));
         }

         if (this.properties.containsKey("block.request.on.dos.cache.exception")) {
            this.blockRequestOnDosCacheException = Boolean.parseBoolean(this.properties.getProperty("block.request.on.dos.cache.exception"));
         }

         if (this.properties.containsKey("xml.schema.version")) {
            String xsdVersion = this.properties.getProperty("xml.schema.version");
            if (!"1.0".equals(xsdVersion) && !"1.1".equals(xsdVersion)) {
               throw new RuntimeException("Invalid xml schema version '" + xsdVersion + "' is specified");
            }

            this.xmlSchemaVersion = Float.parseFloat(xsdVersion);
         }

         if (this.properties.containsKey("enable.xsd11.cta.full.xpath.checking")) {
            this.xsd11CtaFullXpathChecking = "true".equalsIgnoreCase(this.properties.getProperty("enable.xsd11.cta.full.xpath.checking"));
         }

         if (this.properties.containsKey("request.dispatcher.validation.mode")) {
            this.reqDispValidationMode = SecurityFilterProperties.DispatcherValidationMode.propertyToEnum(
               this.properties.getProperty("request.dispatcher.validation.mode")
            );
         }

         if (this.properties.containsKey("normalization.form")) {
            this.normalizationForm = SecurityFilterProperties.NormalizationForm.propertyToEnum(this.properties.getProperty("normalization.form"));
         }

         if (this.properties.containsKey("enable.normalization")) {
            this.isNormalizationEnabled = "true".equalsIgnoreCase(this.properties.getProperty("enable.normalization"));
         }

         if (this.properties.containsKey("add.urlparam.frameorigin.to.redirecturl")) {
            this.addURLParamFrameoriginToRedirectURL = "true".equalsIgnoreCase(this.properties.getProperty("add.urlparam.frameorigin.to.redirecturl"));
         }

         if (this.properties.containsKey("follow.servlet.std.for.urlpath")) {
            this.followServletStdForUrlPath = SecurityFilterProperties.FollowServletStdMode.propertyToEnum(
               this.properties.getProperty("follow.servlet.std.for.urlpath")
            );
         }

         if (this.properties.containsKey("temp.fileupload.dir.monitoring.enable")) {
            this.tempFileUploadDirMonitoring.setEnable(Boolean.parseBoolean(this.properties.getProperty("temp.fileupload.dir.monitoring.enable")));
         }

         if (this.properties.containsKey("temp.fileupload.dir.monitoring.schedule.time")) {
            this.tempFileUploadDirMonitoring.setScheduleTime(Long.parseLong(this.properties.getProperty("temp.fileupload.dir.monitoring.schedule.time")));
         }

         if (this.properties.containsKey("temp.fileupload.dir.monitoring.threshold.size")) {
            this.tempFileUploadDirMonitoring
               .setThresholdSize(TempFileUploadDirMonitoring.getSizeInBytes(this.properties.getProperty("temp.fileupload.dir.monitoring.threshold.size")));
         }

         if (this.properties.containsKey("allow.csrf.param.in.querystring")) {
            this.allowCSRFParamInQS = "true".equalsIgnoreCase(this.properties.getProperty("allow.csrf.param.in.querystring"));
         }

         if (this.properties.containsKey("enable.request.uri.normalization")) {
            this.enableRequestURINormalization = "true".equalsIgnoreCase(this.properties.getProperty("enable.request.uri.normalization"));
         }

         if (this.properties.containsKey("enable.host.override")) {
            this.enableHostOverride = "true".equalsIgnoreCase(this.properties.getProperty("enable.host.override"));
            if (this.enableHostOverride) {
               if (this.properties.containsKey("forwarded.host.header.name")) {
                  this.forwardedHostHeaderName = this.properties.getProperty("forwarded.host.header.name");
                  if (!SecurityUtil.isValid(this.forwardedHostHeaderName)) {
                     throw new RuntimeException("Invalid Property Configuration :: Invalid value configured for security property 'forwarded.host.header.name'");
                  }
               }

               String domainStr = this.properties.getProperty("forwarded.host.allowed.domains");
               this.addAllowedForwardedHosts(domainStr);
            }
         }

         if (this.properties.containsKey("disable.cors.check.for.browser.extension.request")) {
            this.disableCORSCheckForBrowserExtensionReq = "true"
               .equalsIgnoreCase(this.properties.getProperty("disable.cors.check.for.browser.extension.request"));
         }

         if (this.properties.containsKey("desk.domain")) {
            this.deskDomain = this.properties.getProperty("desk.domain");
         }

         if (this.properties.containsKey("max.len.for.paramvalue.in.application.log")) {
            this.maxLenForParamValInAppLog = Integer.parseInt(this.properties.getProperty("max.len.for.paramvalue.in.application.log"));
         }

         if (this.properties.containsKey("json.api.validation.template.config.files")) {
            String configFiles = this.properties.getProperty("json.api.validation.template.config.files");
            this.jsonAPIValidationTemplateConfFiles = SecurityUtil.isValid(configFiles) ? configFiles : this.jsonAPIValidationTemplateConfFiles;
         }

         if (this.properties.containsKey("zoho.security.control.server.url")) {
            String zohoSecurityHost = this.properties.getProperty("zoho.security.control.server.url");
            zohoSecurityServerHost = SecurityUtil.isValid(zohoSecurityHost) ? zohoSecurityHost : zohoSecurityServerHost;
         }

         if (this.properties.containsKey("enable.fileupload.after.authentication")) {
            this.fileUploadAfterAuthentication = "true".equalsIgnoreCase(this.properties.getProperty("enable.fileupload.after.authentication"));
         }

         if (this.properties.containsKey("set.global.documentbuilderfactory.to.xerces")
            && !this.setGlobalDocumentBuilderFactory
            && "true".equalsIgnoreCase(this.properties.getProperty("set.global.documentbuilderfactory.to.xerces"))) {
            DOMParser.setGlobalDocumentBuilderFactoryToXerces();
            this.setGlobalDocumentBuilderFactory = true;
         }

         if (this.properties.containsKey("api.impact.provider")) {
            String apiImpactProviderClass = this.properties.getProperty("api.impact.provider");
            if (apiImpactProviderClass != null) {
               ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
               this.apiImpactProvider = (APIImpactProvider)classLoader.loadClass(apiImpactProviderClass).newInstance();
            }
         }

         if (this.properties.containsKey("payload.encryption.key.manager")) {
            String peKeyManagerClass = this.properties.getProperty("payload.encryption.key.manager");
            if (peKeyManagerClass != null) {
               ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
               this.payloadEncryptionKeyManager = (PayloadEncryptionKeyManager)classLoader.loadClass(peKeyManagerClass).newInstance();
            }
         }

         if (this.properties.containsKey("enable.full.payload.encryption")) {
            this.enableFullPayloadEncryption = "true".equalsIgnoreCase(this.properties.getProperty("enable.full.payload.encryption"));
         }

         if (this.properties.containsKey("enable.request.payload.encryption")) {
            this.enableRequestPayloadEncryption = "true".equalsIgnoreCase(this.properties.getProperty("enable.request.payload.encryption"));
         }

         if (this.properties.containsKey("enable.response.payload.encryption")) {
            this.enableResponsePayloadEncryption = "true".equalsIgnoreCase(this.properties.getProperty("enable.response.payload.encryption"));
         }

         if (this.properties.containsKey("disable.payload.encryption.querystring.decryption")) {
            this.disablePayloadEncryptionQuerystringDecryption = "true"
               .equalsIgnoreCase(this.properties.getProperty("disable.payload.encryption.querystring.decryption"));
         }

         if (this.properties.containsKey("set.payload.encryption.cookie")) {
            this.setPayloadEncryptionCookie = "true".equalsIgnoreCase(this.properties.getProperty("set.payload.encryption.cookie"));
         }

         if (this.properties.containsKey("json.parser.type")) {
            this.jsonParserType = SecurityFilterProperties.JsonParserType.propertyToEnum(this.properties.getProperty("json.parser.type"));
         }

         if (this.properties.containsKey("enable.jackson.jsonreadfeatures")) {
            String jacksonFeaturesToEnable = this.properties.getProperty("enable.jackson.jsonreadfeatures");
            if (SecurityUtil.isValid(jacksonFeaturesToEnable)) {
               this.enabledJacksonReadFeatures = new ArrayList<>();
               String[] features = jacksonFeaturesToEnable.split(",");

               for (String feature : features) {
                  this.enabledJacksonReadFeatures.add(JsonReadFeature.valueOf(feature.trim()));
               }
            }
         }

         if (this.properties.containsKey("enable.payload.encryption.key.timeout")) {
            this.enablePayloadEncryptionKeyTimeout = "true".equalsIgnoreCase(this.properties.getProperty("enable.payload.encryption.key.timeout"));
         }

         if (this.properties.containsKey("payload.encryption.key.timeoutinmillis")) {
            this.payloadEncryptionKeyTimeOutInMillis = Integer.parseInt(this.properties.getProperty("payload.encryption.key.timeoutinmillis"));
            if (this.payloadEncryptionKeyTimeOutInMillis < 0) {
               throw new RuntimeException(
                  "Invalid payload encryption key timeout configuration :: 'payload.encryption.key.timeoutinmillis' property value should be a positive integer value"
               );
            }
         }

         if (this.properties.containsKey("webhook.url.validation.mode")) {
            this.webhookUrlValidationMode = SecurityFilterProperties.WebhookURLValidationMode.propertyToEnum(
               this.properties.getProperty("webhook.url.validation.mode")
            );
         }

         if (this.properties.containsKey("enable.jwt.systemauth.token.generation")) {
            enableJwtSystemAuthTokenGeneration = "true".equalsIgnoreCase(this.properties.getProperty("enable.jwt.systemauth.token.generation"));
         }

         if (this.properties.containsKey("enable.jwt.systemauth.token.verification")) {
            enableJwtSystemAuthTokenVerification = "true".equalsIgnoreCase(this.properties.getProperty("enable.jwt.systemauth.token.verification"));
         }

         if (this.properties.containsKey("waf.temp.dir")) {
            String tmpPath = this.properties.getProperty("waf.temp.dir");
            if (!SecurityUtil.isValid(tmpPath)) {
               throw new RuntimeException("Invalid value configured for property :: 'waf.temp.dir'");
            }

            tempDirectory = tmpPath;
            CoreFileUtil.tempDirectory = tempDirectory;
         }

         if (this.properties.containsKey("zoho.security.portal.id")) {
            this.zohoSecurityPortalId = this.properties.getProperty("zoho.security.portal.id");
         }

         if (this.properties.containsKey("max.part.header.size")) {
            String value = this.properties.getProperty("max.part.header.size");
            if (!SecurityUtil.isValid(value)) {
               logger.log(Level.SEVERE, "Invalid value configured for property :: 'max-part-header-size'");
               throw new IAMSecurityException("INVALID_CONFIGURATION");
            }

            int maxPartHeaderSize = Integer.parseInt(value);
            if (maxPartHeaderSize <= 0) {
               logger.log(Level.SEVERE, "The value for the security property \"max.part.header.size\" must be greater than 0.");
               throw new IAMSecurityException("INVALID_CONFIGURATION");
            }

            this.maxPartHeaderSize = maxPartHeaderSize;
         }
      }
   }

   public static boolean isEnabledJwtSystemAuthTokenGeneration() {
      return enableJwtSystemAuthTokenGeneration;
   }

   public static boolean isEnabledJwtSystemAuthTokenVerification() {
      return enableJwtSystemAuthTokenVerification;
   }

   public boolean isQueryStringDecryptionDisabled() {
      return this.disablePayloadEncryptionQuerystringDecryption;
   }

   boolean isEnabledPayloadEncryptionCookieSet() {
      return this.setPayloadEncryptionCookie;
   }

   void addAllowedForwardedHosts(String allowedDomains) {
      if (!SecurityUtil.isValid(allowedDomains)) {
         throw new RuntimeException(
            "Invalid Property Configuration :: Property 'forwarded.host.allowed.domains' should be specified if 'enable.host.override' set to true"
         );
      } else {
         this.allowedForwardedHosts = new ArrayList<>();

         for (String domain : allowedDomains.split(",")) {
            this.allowedForwardedHosts.add(domain.trim());
         }

         if (this.allowedForwardedHosts.size() <= 1 || !this.allowedForwardedHosts.contains("trusted") && !this.allowedForwardedHosts.contains("all")) {
            if (!this.forwardedHostHeaderName.equalsIgnoreCase("LB_FORWARDED_HOST") && this.allowedForwardedHosts.contains("all")) {
               throw new RuntimeException(
                  "Invalid Property Configuration :: 'all' configured in property 'forwarded.host.allowed.domains' not allowed for custom forwarded.host.header.name specified"
               );
            }
         } else {
            throw new RuntimeException(
               "Invalid Property Configuration :: Either 'trusted' or 'all' or specific domains should be configured in property 'forwarded.host.allowed.domains'"
            );
         }
      }
   }

   public boolean isFullPayloadEncryptionEnabled() {
      return this.enableFullPayloadEncryption;
   }

   public boolean isRequestPayloadEncryptionEnabled() {
      return this.enableRequestPayloadEncryption;
   }

   public boolean isResponsePayloadEncryptionEnabled() {
      return this.enableResponsePayloadEncryption;
   }

   public APIImpactProvider getAPIImpactProvider() {
      return this.apiImpactProvider;
   }

   public boolean isEnabledRequestURINormalization() {
      return this.enableRequestURINormalization;
   }

   public boolean isEnabledHostOverride() {
      return this.enableHostOverride;
   }

   public boolean isCSPReportURIEnabled() {
      return this.isCSPReportURIEnabled;
   }

   public String getCSPReportURI() {
      return this.cspReportURI;
   }

   public String getForwardedHostHeaderName() {
      return this.forwardedHostHeaderName;
   }

   public List<String> getAllowedForwardedHosts() {
      return this.allowedForwardedHosts;
   }

   public boolean isAllowedCSRFParamInQS() {
      return this.allowCSRFParamInQS;
   }

   public boolean addURLParamFrameoriginToRedirectURL() {
      return this.addURLParamFrameoriginToRedirectURL;
   }

   public float getXmlSchemaVersion() {
      return this.xmlSchemaVersion;
   }

   boolean isEnabledXMLSchemaVersion11() {
      return this.xmlSchemaVersion == 1.1F;
   }

   public boolean isEnabledXSD11CTAFullXpathChecking() {
      return this.xsd11CtaFullXpathChecking;
   }

   public boolean isEnabledLockInfoCache() {
      return this.enableLockInfoCache;
   }

   public double getScaleFactorLockInfoBlock() {
      return this.scaleFactorLockInfoBlock;
   }

   public void setScaleFactorLockInfoBlock(double scaleFactorLockInfoBlock) {
      this.scaleFactorLockInfoBlock = scaleFactorLockInfoBlock;
   }

   public boolean isBlockRequestOnDosCacheException() {
      return this.blockRequestOnDosCacheException;
   }

   public boolean isStartLiveWindowCleanerScheduler() {
      return this.startLiveWindowCleanerScheduler;
   }

   public boolean isEnabledCSRFSamesiteStrictTmpCookie() {
      return this.enableCSRFSamesiteStrictTmpcookie;
   }

   public HttpCookie.SAMESITE getCSRFCookieSamesiteMode() {
      return this.csrfCookieSamesiteMode;
   }

   public boolean isCSRFSamesiteStrictModeEnabledByDefault() {
      return this.csrfCookieSamesiteMode == HttpCookie.SAMESITE.STRICT;
   }

   public boolean isTikaFileContentAndNameBasedDetectionEnabled() {
      return this.enableTikaFileContentAndNameBasedDetection;
   }

   public boolean isTrimEnabled() {
      return this.trimEnabled;
   }

   public static void disableRedisInstrumentation() {
      disableRedisInstrumentation = true;
   }

   public static boolean isRedisInstrumentationDisabled() {
      return disableRedisInstrumentation;
   }

   public boolean isEnabledIndividualOccurrenceCheckForDynamicParams() {
      return this.enableIndividualOccurrenceCheckForDynamicParams;
   }

   public boolean isEnabledMinOccurrenceCheckForEmptyJsonObject() {
      return this.enableMinOccurrenceCheckForEmptyJsonObject;
   }

   public static int getPatternMatcherTimeoutInMillis() {
      return patternMatcherTimeOutInMillis;
   }

   public static int getPatternMatcherMaxIterationCount() {
      return patternMatcherMaxIterationCount;
   }

   public boolean maskAllParamValuesOnError() {
      return this.maskAllParamValuesOnError;
   }

   public boolean isInputStreamValidationLogMode() {
      return this.inputStreamValidationMode == SecurityFilterProperties.InputStreamValidationMode.LOG;
   }

   public boolean isInputStreamValidationErrorMode() {
      return this.inputStreamValidationMode == SecurityFilterProperties.InputStreamValidationMode.ERROR;
   }

   public boolean isInputStreamValidationModeEnabled() {
      return this.inputStreamValidationMode != null;
   }

   public int getDynamicParamsMaxOccurrenceLimit() {
      return this.dynamicParamsMaxOccurrenceLimit;
   }

   public boolean isInputStreamLogEnabled() {
      return this.logInputStream;
   }

   public boolean isExtraParamMaskingEnabled() {
      return this.maskExtraParam;
   }

   public boolean isIgnoreExtraParamMaskingEnabled() {
      return this.maskIgnoreExtraParam;
   }

   public boolean handleErrorPageHip() {
      return this.handleErrorPageHip;
   }

   public boolean handleErrorPageJsonResponse() {
      return this.handleErrorPageJsonResponse;
   }

   public List<String> getSecretRequestParamsFromProperty() {
      return this.agentProxy != null && this.agentProxy.getApiHttpRequestParamSecretNames() != null
         ? this.agentProxy.getApiHttpRequestParamSecretNames()
         : this.secretRequestParamNames;
   }

   public List<String> getSecretRequestHeadersFromProperty() {
      return this.agentProxy != null && this.agentProxy.getApiHttpRequestHeaderSecretNames() != AppConfigurationConstant.API_HTTP_REQUEST_HEADER_SECRETNAMES_DV
         ? this.agentProxy.getApiHttpRequestHeaderSecretNames()
         : this.secretRequestHeaderNames;
   }

   public List<String> getSecretResponseHeadersFromProperty() {
      return this.agentProxy != null && this.agentProxy.getApiHttpResponseHeaderSecretNames() != null
         ? this.agentProxy.getApiHttpResponseHeaderSecretNames()
         : this.secretResponseHeaderNames;
   }

   public String getreqInfoFileHashAlgorithmFromProperty() {
      return this.agentProxy != null && this.agentProxy.getApiHttpUploadFileHashAlgorithm() != null
         ? this.agentProxy.getApiHttpUploadFileHashAlgorithm()
         : this.reqInfoFileHashAlgorithm;
   }

   public boolean isenableReqInfoFileHashFromProperty() {
      return this.agentProxy != null ? this.agentProxy.isApiHttpUploadFileHashEnabled() : this.enableReqInfoFileHash;
   }

   public boolean allowProxyURLRedirect() {
      return this.allowProxyURLRedirect;
   }

   public int getURLRedirectMaxLimit() {
      return this.urlRedirectMaxLimit;
   }

   public boolean isSetAPIRateLimitResponseHeader() {
      return this.isSetAPIRateLimitResponseHeader;
   }

   public boolean isDisabledOldThrottleConfig() {
      return this.disableOldThrottleConfig;
   }

   public boolean isEnabledPostMethodRedirect() {
      return this.enablePostMethodRedirect;
   }

   public int[] getCaptchaImageDimensions() {
      return this.captchaImageDimensions;
   }

   public boolean isIgnoreExtraParam() {
      return this.ignoreExtraParam;
   }

   public boolean isIgnoreJSONExtraKey() {
      return this.ignoreJSONExtraKey;
   }

   public boolean isEnableHSTS() {
      return this.enableHSTS;
   }

   public boolean enableHSTSRedirection() {
      return this.enableHSTSRedirection;
   }

   public String[] getHSTSAllowedDomains() {
      return this.hstsAlloweddomains;
   }

   public boolean isAllowImportURLRedirect() {
      return this.allowImportURLRedirect;
   }

   public boolean dbCacheForServiceScopeThrottles() {
      return this.dbCacheForServiceScopeThrottles;
   }

   public void loadRunTimeCacheConfigurations() {
      List<CacheConfiguration> configurations = this.provider.getCacheConfigurations();
      if (configurations != null) {
         for (CacheConfiguration configuration : configurations) {
            if (!configuration.credentialsProvided() && !configuration.isSasDependant()) {
               if (configuration.getConfigurationType() == CacheConfiguration.ConfigurationType.REDIS_SENTINEL) {
                  this.setCacheConfigurationCredentials(configuration, configuration.getMasterName());
               } else {
                  if (configuration.getClusterIP() == null) {
                     throw new RuntimeException("Cluster IP must be configured for On Premise services");
                  }

                  this.setCacheConfigurationCredentials(configuration, configuration.getClusterIP());
               }
            }

            this.addCacheConfiguration(configuration);
         }
      }
   }

   protected void setCacheConfigurationCredentials(CacheConfiguration cacheConfiguration, String redisHost) {
      cacheConfiguration.setUsername(this.provider.getCacheUsername(redisHost));
      cacheConfiguration.setPassword(this.provider.getCachePassword(redisHost));
   }

   private void validateCacheConfigurations() {
      if (this.cacheConfigurationMap != null) {
         for (List<CacheConfiguration> cacheConfigurations : this.cacheConfigurationMap.values()) {
            for (CacheConfiguration cacheConfiguration : cacheConfigurations) {
               try {
                  String result = RedisCacheAPI.ping(cacheConfiguration);
                  logger.log(Level.INFO, "CacheConfiguration validation result is {0}. {1}", new Object[]{result, cacheConfiguration});
               } catch (Exception var6) {
                  logger.log(Level.SEVERE, "Invalid {0}, Error Msg: {1}", new Object[]{cacheConfiguration, var6.getMessage()});
               }
            }
         }
      }
   }

   public void initInlineVariables() {
      if (this.cacheConfigurationMap != null) {
         List<CacheConfiguration> cacheConfigurations = this.cacheConfigurationMap.get(CacheConstants.PoolNames.HIP.name());
         if (cacheConfigurations != null) {
            this.captchaCache = cacheConfigurations.get(0);
            AccessInfo.setRedisCacheConfigurationOfHip(this.captchaCache);
         }
      }
   }

   public void addCacheConfiguration(CacheConfiguration cacheConfiguration) {
      if (this.cacheConfigurationMap == null) {
         this.cacheConfigurationMap = new HashMap<>();
      }

      List<CacheConfiguration> cacheConfigurationList = this.cacheConfigurationMap.get(cacheConfiguration.getPoolName());
      if (cacheConfigurationList == null) {
         cacheConfigurationList = new ArrayList<>();
         this.cacheConfigurationMap.put(cacheConfiguration.getPoolName(), cacheConfigurationList);
      }

      cacheConfigurationList.add(cacheConfiguration);
      this.addCacheConfigShardTupleList(cacheConfiguration);
   }

   public void addCacheConfigShardTupleList(CacheConfiguration cacheConfiguration) {
      if (this.poolNamevsCacheConfigShardMap == null) {
         this.poolNamevsCacheConfigShardMap = new HashMap<>();
      }

      Tuple<String, String> cacheConfigTuple = new Tuple(cacheConfiguration.getPoolName(), cacheConfiguration.getShardType());
      List<CacheConfiguration> cacheConfigurationList = this.poolNamevsCacheConfigShardMap.get(cacheConfigTuple);
      if (cacheConfigurationList == null) {
         cacheConfigurationList = new ArrayList<>();
         this.poolNamevsCacheConfigShardMap.put(cacheConfigTuple, cacheConfigurationList);
      }

      cacheConfigurationList.add(cacheConfiguration);
   }

   public List<CacheConfiguration> getCacheConfigurationList(String poolName) {
      return this.cacheConfigurationMap != null ? this.cacheConfigurationMap.get(poolName) : null;
   }

   public List<CacheConfiguration> getCacheConfigurationShardList(Tuple<String, String> cacheConfigTuple) {
      return this.poolNamevsCacheConfigShardMap != null ? this.poolNamevsCacheConfigShardMap.get(cacheConfigTuple) : null;
   }

   public Map<String, List<CacheConfiguration>> getCacheConfigurationMap() {
      return this.cacheConfigurationMap;
   }

   protected CacheConfiguration getCaptchaCache() {
      return this.captchaCache;
   }

   public void addContentTypeRule(ContentTypeRule contentTypeRule) {
      this.contentTypeRuleMap.put(contentTypeRule.getName(), contentTypeRule);
   }

   public ContentTypeRule getContentTypeRule(String name) {
      return this.contentTypeRuleMap.get(name);
   }

   protected void addMetadataRemovalPolicy(MetadataRemovalPolicy metadataRemovalPolicy) {
      if (this.metadataRemovalPolicyMap == null) {
         this.metadataRemovalPolicyMap = new HashMap<>();
      } else if (this.metadataRemovalPolicyMap.containsKey(metadataRemovalPolicy.getName())) {
         throw new RuntimeException("Invalid Configuration :: Duplicate metadata-removal-policy: '" + metadataRemovalPolicy.getName() + "' is configured");
      }

      this.metadataRemovalPolicyMap.put(metadataRemovalPolicy.getName(), metadataRemovalPolicy);
   }

   public MetadataRemovalPolicy getMetadataRemovalPolicy(String name) {
      return this.metadataRemovalPolicyMap != null ? this.metadataRemovalPolicyMap.get(name) : null;
   }

   public boolean isDisabledServiceURLThrottles() {
      return this.disableServiceURLThrottles;
   }

   public boolean isConvertServiceUrlRollingThrottlesIntoAppserver() {
      return this.convertServiceUrlRollingThrottlesIntoAppserver;
   }

   public boolean isConvertServiceScopeThrottlesIntoAppserverScope() {
      return this.convertServiceScopeThrottlesIntoAppserverScope;
   }

   public boolean isEnabledPatchMethodMinOccurCheck() {
      return this.enablePatchMethodMinOccurCheck;
   }

   public SecurityFilterProperties.RequestHeaderValidationMode getReqHeaderValidationMode() {
      return this.reqHeaderValidationMode;
   }

   public boolean isRequestHeaderValidationEnabled() {
      return SecurityFilterProperties.RequestHeaderValidationMode.DISABLE != this.reqHeaderValidationMode;
   }

   public SecurityFilterProperties.RequestHeaderValidationMode getInternalReqHeaderValidationMode() {
      return this.internalReqHeaderValidationMode;
   }

   public SecurityFilterProperties.ErrorPageValidationMode getErrorPageValidationMode() {
      return this.errorPageValidationMode;
   }

   public static Proxy getProxy() {
      return proxy != null ? proxy.get(0) : null;
   }

   public static List<Proxy> getProxyList() {
      return proxy;
   }

   public boolean isEnableXHTTPMethodOverrideOption() {
      return this.enableXHTTPMethodOverrideOption;
   }

   public boolean isEnableFileRuleOverrideOption() {
      return this.enableFileRuleOverrideOption;
   }

   public boolean isDisablePathParameterURIDecodingCheck() {
      return this.disablePathParamURIDecodingCheck;
   }

   public boolean isBlockReqOnQuerystringDecodingFail() {
      return this.blockReqOnQuerystringDecodingFail;
   }

   public Map<String, RegexRule> getRegexes() {
      return this.regexRuleMap;
   }

   public String getRequestEncoding() {
      return this.requestEncoding;
   }

   public void setRequestEncoding(String encoding) {
      this.requestEncoding = encoding;
   }

   public String getResponseEncoding() {
      return this.responseEncoding;
   }

   public void setResponseEncoding(String encoding) {
      this.responseEncoding = encoding;
   }

   public boolean ignoreTrailingSlash() {
      return this.ignoreTrailingSlash;
   }

   public void ignoreTrailingSlash(boolean ignore) {
      this.ignoreTrailingSlash = ignore;
   }

   public boolean isXSSFilterLogEnabled() {
      return this.enableXSSFilterLog;
   }

   public void enableXSSFilterLog(boolean status) {
      this.enableXSSFilterLog = status;
   }

   public boolean isXSSPatternDetectEnabled() {
      return this.enableXSSPatternDetect;
   }

   public void enableXSSPatternDetect(boolean status) {
      this.enableXSSPatternDetect = status;
   }

   public boolean isPutMinoccurCheckDisabled() {
      return this.disablePutMinoccurCheck;
   }

   public boolean isXSSPatternDetectForFilterDisabled() {
      return this.disableXSSPatternDetectForFilter;
   }

   public static String getProxyHost() {
      return proxyHostList != null ? proxyHostList.get(0) : null;
   }

   public static List<String> getProxyHostList() {
      return proxyHostList;
   }

   public static String getProxyPort() {
      return proxyPortAsStr;
   }

   static String getProxyUserName() {
      return proxyUserName;
   }

   static String getProxyPassword() {
      return proxyPassword;
   }

   public String getErrorLabel() {
      return this.labelStr;
   }

   public HashMap<String, String> getDefaultLabelMap() {
      return this.defaultLabelMap;
   }

   public String getLabelMessage(String errorCode) {
      return this.defaultLabelMap != null ? this.defaultLabelMap.get(errorCode) : null;
   }

   public boolean isCaptchURL(HttpServletRequest request) {
      String uri = SecurityUtil.getRequestPath(request);
      return this.showCaptchaURL.equals(uri);
   }

   public boolean isDevelopmentMode() {
      return this.developmentMode;
   }

   public boolean isTestMode() {
      return this.testMode;
   }

   public static boolean isUsingIAMAuth() {
      return useIAM;
   }

   public static boolean isUsingIAMImpl() {
      return usingIAMImpl;
   }

   public boolean isEnableXSSTimeoutMatcher() {
      return this.enableXSSTimeoutMatcher;
   }

   void addExtraParamRule(ParameterRule rule) {
      this.extraParamRule = rule;
   }

   public ParameterRule getExtraParamRule() {
      return this.extraParamRule;
   }

   protected void addExtraJSONKeyRule(ParameterRule rule) {
      this.extraJSONKeyRule = rule;
   }

   protected ParameterRule getExtraJSONKeyRule() {
      return this.extraJSONKeyRule;
   }

   public String[] getConfiguredFilePaths() {
      return this.filePaths;
   }

   public int getMaxPartHeaderSize() {
      return this.maxPartHeaderSize;
   }

   public List<String> getDefaultConfigurationsFiles() {
      return defaultConfigFiles;
   }

   public void addProxyURL(Element element) {
      ProxyURL pu = new ProxyURL(element, this.properties);
      if (pu.isProxyURLInRegex()) {
         this.proxyURLPatterns.put(pu.getPathPattern(), pu);
      } else {
         this.proxyURLs.put(pu.getPath(), pu);
      }

      logger.log(Level.FINE, "Added proxy url {0}", pu);
   }

   public ProxyURL getProxyURL(HttpServletRequest request) {
      String uri = SecurityUtil.getRequestURI(request);
      uri = SecurityUtil.ignoreURIPrefixAndTrailingSlash(uri, this);
      ProxyURL resultProxyURL = this.getProxyURL(uri);
      if (resultProxyURL == null) {
         return null;
      } else {
         if (!this.proxyURLValidationStatus) {
            this.validateProxyRules();
            this.proxyURLValidationStatus = true;
            resultProxyURL = this.getProxyURL(uri);
         }

         return resultProxyURL;
      }
   }

   private ProxyURL getProxyURL(String uri) {
      ProxyURL resultProxyURL = this.proxyURLs.get(uri);
      if (resultProxyURL == null) {
         for (Entry<Pattern, ProxyURL> entrySet : this.proxyURLPatterns.entrySet()) {
            Pattern urlPattern = entrySet.getKey();
            if (SecurityUtil.matchPattern(uri, urlPattern, patternMatcherTimeOutInMillis, patternMatcherMaxIterationCount)) {
               resultProxyURL = entrySet.getValue();
               break;
            }
         }
      }

      return resultProxyURL;
   }

   synchronized void validateProxyRules() {
      this.validateProxyRules(false);
   }

   void validateProxyRules(boolean isInit) {
      if (this.authProvider != null) {
         this.validateRemoteServer(new LinkedList<>(this.proxyURLs.values()), isInit);
         this.validateRemoteServer(new LinkedList<>(this.proxyURLPatterns.values()), isInit);
      }
   }

   private void validateRemoteServer(Collection<ProxyURL> proxyRules, boolean isInit) {
      for (ProxyURL proxyrule : proxyRules) {
         if (proxyrule.allowCookie() && proxyrule.allowHeaders()) {
            String remoteServer = proxyrule.getRemoteServer();

            try {
               String domain = SecurityUtil.getDomainWithPort(remoteServer);
               if (domain == null) {
                  logger.log(
                     Level.SEVERE,
                     " Invalid Proxy Configuration : remote-server [{0} ] configured for the path {1} is not valid",
                     new Object[]{remoteServer, proxyrule.getPath()}
                  );
                  throw new IAMSecurityException("INVALID_PROXY_CONFIGURATION");
               }

               if (!MAIN_ZOHO_DOMAINS.matcher(domain).matches() && !this.authProvider.isTrustedDomain(domain)) {
                  if (isInit) {
                     logger.log(
                        Level.SEVERE,
                        " Invalid Proxy Configuration : remote-server [{0} ] configured for the path {1} does not matched with IAM trusted domain list ",
                        new Object[]{remoteServer, proxyrule.getPath()}
                     );
                     throw new IAMSecurityException("INVALID_PROXY_CONFIGURATION");
                  }

                  logger.log(
                     Level.SEVERE,
                     " Invalid Proxy Configuration : remote-server [{0} ] configured for the path {1} does not matched with IAM trusted domain list and removed from the proxyurl map ",
                     new Object[]{remoteServer, proxyrule.getPath()}
                  );
                  if (proxyrule.isProxyURLInRegex()) {
                     this.proxyURLPatterns.remove(proxyrule.getPathPattern());
                  } else {
                     this.proxyURLs.remove(proxyrule.getPath());
                  }
               }
            } catch (IAMSecurityException var7) {
               throw var7;
            } catch (Exception var8) {
               logger.log(
                  Level.SEVERE,
                  " ZSEC PROXYURL : Proxy URL Validation failed , Exception : {0}, remote-server : {1}, proxy path : {2}",
                  new Object[]{var8.getMessage(), remoteServer, proxyrule.getPath()}
               );
               if (isInit) {
                  this.proxyURLValidationStatus = false;
                  break;
               }

               throw var8;
            }
         }
      }
   }

   boolean allowEmptyValue() {
      return this.allowEmptyValue;
   }

   boolean allowInvalidValue() {
      return this.allowInvalidValue;
   }

   boolean isInvalidJSONContentBlocked(SecurityFilterProperties.JSON_INVALID_VALUE_TYPE invalidToken) {
      return this.json_Invalid_Values_List.contains(invalidToken);
   }

   public boolean reInitConfiguration() throws Exception {
      long lastModifiedTime = -1L;

      for (File f : this.securityFiles) {
         if (lastModifiedTime < f.lastModified()) {
            lastModifiedTime = f.lastModified();
         }
      }

      if (this.lastUpdatedTime < lastModifiedTime) {
         this.reInit(lastModifiedTime);
         return true;
      } else {
         return false;
      }
   }

   public synchronized void reInit(long lastModifiedTime) throws Exception {
      if (this.lastUpdatedTime < lastModifiedTime) {
         this.regexRuleMap = new HashMap<>();
         this.urlRuleMap = new HashMap<>();
         this.urlPatternRuleMap = new LinkedHashMap<>();
         this.allUrlRules = new HashMap<>();
         this.xssUtilMap = new HashMap<>();
         this.jsonTemplateRuleMap = new HashMap<>();
         this.templateRuleMap = new HashMap<>();
         this.paramGroupRuleMap = new HashMap<>();
         this.jsonKeyGroupRuleMap = new HashMap<>();
         this.paramGroupCriteriaRuleMap = null;
         this.jsonKeyGroupCriteriaRuleMap = null;
         this.contentTypes = new HashMap<>();
         this.contentTypesXSS = new HashMap<>();
         this.proxyURLs = new HashMap<>();
         this.proxyURLPatterns = new LinkedHashMap<>();
         this.allProxyURLRules = new ArrayList<>();
         commonRegexRuleMap = new HashMap<>();
         this.safeResponseHeadersMap = new HashMap<>();
         this.defaultDisableSafeHeaders = new ArrayList<>();
         this.defaultResponseHeaderMap = new HashMap<>();
         this.urlValidatorRuleMap = new HashMap<>();
         this.zipSanitizerRuleMap = new HashMap<>();
         this.allowedServicesViaProxy = null;
         this.xmlSchemaRuleMap = null;
         this.defaultRequestHeadersRuleWithStrictName = new HashMap<>();
         this.defaultRequestHeadersRuleWithRegexName = new HashMap<>();
         this.defaultSecretRequestHeaderNames = new ArrayList<>();
         this.internalRequestHeadersWithStrictName = new HashMap<>();
         this.internalSecretRequestHeaderNames = new ArrayList<>();
         this.exceptionRuleMap = new HashMap<>();
         this.piiDetectorRule = null;
         piiDetector = null;
         this.avConfig = null;
         this.antiMalwareClientProvider = null;
         this.overrideAllowedDefaultParams = null;
         this.metadataRemovalPolicyMap = null;
         SecurityRequestWrapper.clearDefaultParamConfiguration();

         for (File file : this.securityFiles) {
            RuleSetParser.initSecurityRules(this, file);
         }

         this.lastUpdatedTime = System.currentTimeMillis();
         this.initAccountsandInlineSecurityRules();
         this.initPiiDetector();
         this.tempFileUploadDirMonitoring.reinit();
         this.dbCacheMetricsMonitoring.reInit();
      }
   }

   public static boolean isTrustedIP(String ipAddress) {
      return trustedIPPattern == null ? false : SecurityUtil.matchPattern(ipAddress, trustedIPPattern);
   }

   public void addXSSUtil(String xssPatternName, XSSUtil xssUtil) {
      if (this.getXSSUtil(xssPatternName) == null) {
         this.xssUtilMap.put(xssPatternName, xssUtil);
      } else {
         throw new RuntimeException("XSS Element Remover with name '" + xssPatternName + "' is already added");
      }
   }

   public XSSUtil getXSSUtil(String xssPatternName) {
      return this.xssUtilMap.get(xssPatternName);
   }

   public void initAccountsandInlineSecurityRules() {
      this.taskToBeScheduledToFetchBlacklistIP = this.blockTorIPAccess;
      this.initPayloadEncryptionKeyManager();
      this.initInlineContentTypeRules();

      for (URLRule urlRule : this.getAllURLRule()) {
         for (ActionRule rule : urlRule.getAllActionRule()) {
            if (rule.isRequestPartialPayloadEncryptionEnabled() && this.payloadEncryptionKeyManager == null) {
               this.payloadEncryptionKeyManager = new WAFPayloadEncryptionKeyManager();
            }

            if (!this.taskToBeScheduledToFetchBlacklistIP && rule.torIPBlockingEnabled()) {
               this.taskToBeScheduledToFetchBlacklistIP = true;
            }

            this.initURLParamInlineRegexes(rule);
            this.validateDefaultParamConfiguration(rule);
            this.initAccountsAttributes(rule);
            this.addSafeAndDefaultResponseHeaders(rule);
            this.initURLRequestHeaderInlineRegexes(rule);
            this.attachRegexPatternToRequestHeaderName(rule.getRequestHeaderMapWithRegexName(), rule.getCookieRule());
            this.addAllowedServicesViaProxy(rule);
            this.addMetadataRemovalMap(rule);
            if (rule.isCaptchaVerificationEnabled() && !SecurityUtil.isValidList(this.getCacheConfigurationList(CacheConstants.PoolNames.HIP.name()))) {
               throw new RuntimeException(
                  "Should configure the <cache-configuration> rule with the pool-name 'HIP' if the <urls> or <url> rule has 'captcha-verification' as 'true'."
               );
            }

            if (SecurityUtil.isValidMap(this.commonThrottlesRuleMap)) {
               rule.addCommonThrottlesRules(this.commonThrottlesRuleMap);
               List<ThrottlesRule> rollingThrottleRules = this.commonThrottlesRuleMap.get(ThrottlesRule.Windows.ROLLING);
               if (rollingThrottleRules != null) {
                  for (ThrottlesRule rollingThrottleRule : rollingThrottleRules) {
                     if (ActionRule.isSkipHipDigestParamFromExtraParamValidation(rollingThrottleRule)) {
                        rule.skipHipDigestParamFromExtraParamValidation = true;
                        break;
                     }
                  }
               }
            }

            if (this.isTestMode()) {
               rule.throttlesRuleMap = null;
               rule.disableDynamicThrottles();
            }

            try {
               this.validateFileRuleInlineConfiguration(rule);
            } catch (Exception var10) {
               String logMsg = "Invalid configuration at the <url> rule. Path: {0}, Method: {1}";
               logMsg = rule.getOperationParam() != null ? logMsg + ", OperationParam: {2}" : logMsg;
               logMsg = rule.getOperationValue() != null ? logMsg + ", OperationValue: {3}" : logMsg;
               logger.log(Level.SEVERE, logMsg, new Object[]{rule.getPath(), rule.getMethod(), rule.getOperationParam(), rule.getOperationValue()});
               throw var10;
            }
         }
      }

      this.initTemplateRuleInlineRegexes();
      this.initDefaultParamInlineRegexes();
      this.initOverrideAllowedDefaultParamInlineRegexes();
      this.initXSSUtils();
      this.attachRegexPatternToRequestHeaderName(this.defaultRequestHeadersRuleWithRegexName, this.defaultCookieRule);
      this.attachRegexPatternToRequestHeaderName(null, this.internalCookieRule);
      if (SecurityFilterProperties.RequestHeaderValidationMode.DISABLE != this.internalReqHeaderValidationMode) {
         ParameterRule cookieRule = new ParameterRule(this.csrf_cookie_name, this.csrf_cookie_value_regex, 1, 200);
         cookieRule.setSecret(true);
         cookieRule.storeParameterValue = false;
         if (this.internalCookieRule != null) {
            this.internalCookieRule.getCookieMapWithStrictName().put(this.csrf_cookie_name, cookieRule);
         }
      }

      ParameterRule csrfParamRule = new ParameterRule(this.csrf_param_name, this.csrf_cookie_value_regex, 0, 200);
      csrfParamRule.setMask("partial");
      SecurityRequestWrapper.addDefaultParameter(csrfParamRule.getParamName(), csrfParamRule);
      this.initRequestHeaderInlineRegexes();
      this.initXMLSchemaRules();
      this.initJsonLibrary();
   }

   private void initPayloadEncryptionKeyManager() {
      if ((this.enableFullPayloadEncryption || this.enableRequestPayloadEncryption || this.enableResponsePayloadEncryption)
         && this.payloadEncryptionKeyManager == null) {
         this.payloadEncryptionKeyManager = new WAFPayloadEncryptionKeyManager();
      }
   }

   private void initAccountsAttributes(ActionRule rule) {
      if (this.getAuthenticationProvider() != null) {
         this.getAuthenticationProvider().initAccountsAttributes(rule);
      }
   }

   private void initXMLSchemaRules() {
      if (this.xmlSchemaRuleMap != null) {
         for (XMLSchemaRule schemaRule : this.xmlSchemaRuleMap.values()) {
            schemaRule.initialiseXMLSchema(this);
         }
      }
   }

   public void addRequiredCachePoolNames(ThrottlesRule throttlesRule) {
      if (throttlesRule.getScope() == ThrottlesRule.Scopes.SERVICE) {
         if (this.requiredCachePoolNames == null) {
            this.requiredCachePoolNames = new HashSet<>();
         }

         this.requiredCachePoolNames.add(throttlesRule.getWindow().name());
         if (throttlesRule.getWindow() == ThrottlesRule.Windows.ROLLING
            && !this.requiredCachePoolNames.contains(CacheConstants.PoolNames.HIP.name())
            && ActionRule.isSkipHipDigestParamFromExtraParamValidation(throttlesRule)) {
            this.requiredCachePoolNames.add(CacheConstants.PoolNames.HIP.name());
         }
      }
   }

   private void checkRequiredCacheConfigured() {
      if (!this.isDisabledServiceURLThrottles() && !this.isConvertServiceScopeThrottlesIntoAppserverScope()) {
         if (this.requiredCachePoolNames != null) {
            Set<String> unConfiguredPoolNames = new HashSet<>();

            for (String requiredCachePoolName : this.requiredCachePoolNames) {
               if (this.getCacheConfigurationList(requiredCachePoolName) == null) {
                  unConfiguredPoolNames.add(requiredCachePoolName);
               }
            }

            if (!unConfiguredPoolNames.isEmpty()) {
               logger.log(Level.SEVERE, "Should configure the <cache-configuration> with the pool-names: {0} ", new Object[]{unConfiguredPoolNames});
               throw new IAMSecurityException("INVALID_CONFIGURATION");
            }

            this.requiredCachePoolNames = null;
         }
      }
   }

   private void validateFileRuleInlineConfiguration(ActionRule actionRule) {
      for (UploadFileRule uploadFileRule : actionRule.getUploadFileRuleList()) {
         try {
            this.validateAllowedContentTypesConf(uploadFileRule);
            this.validateContentTypeNameConf(uploadFileRule);
            if (actionRule.getFileUploadMaxSizeInKB() == -1L && actionRule.getMaxRequestSize() == -1L && uploadFileRule.getMaxSizeInKB() == -1L) {
               throw new RuntimeException(
                  "Should configure either \"file-upload-max-size\" or \"max-request-size\" in <url> rule or should configure \"max-size\" in <file> rule."
               );
            }
         } catch (Exception var5) {
            logger.log(Level.SEVERE, "Invalid configuration at the <file> rule. Name: {0}.", new Object[]{uploadFileRule.getFieldName()});
            throw var5;
         }
      }
   }

   private void validateAllowedContentTypesConf(UploadFileRule uploadFileRule) {
      if (uploadFileRule.isAllowedContentTypeRuleConfigured()) {
         for (String allowedContentTypeName : uploadFileRule.getAllowedContentTypes()) {
            if (this.getContentTypeRule(allowedContentTypeName) == null) {
               throw new RuntimeException(
                  "The 'allowed-content-types' attribute has the content-type rule name '" + allowedContentTypeName + "' is not defined."
               );
            }
         }
      }
   }

   private void validateContentTypeNameConf(UploadFileRule uploadFileRule) {
      if (uploadFileRule.getAllowedContentTypesName() != null) {
         for (String allowedContentTypeName : uploadFileRule.getAllowedContentTypesName()) {
            if (this.getContentTypes(allowedContentTypeName) == null) {
               throw new RuntimeException("The 'content-type-name' attribute has the content-type rule name '" + allowedContentTypeName + "' is not defined.");
            }
         }
      }
   }

   private void initInlineContentTypeRules() throws RuntimeException {
      for (ContentTypeRule rule : this.contentTypeRuleMap.values()) {
         rule.initExtendedContentTypeRulesIfPresent(this.contentTypeRuleMap);
         rule.validateConfigurationAgainstTika();
      }
   }

   private void initURLRequestHeaderInlineRegexes(ActionRule rule) {
      this.addRequestHeaderInlineRegexes(rule.getRequestHeaderMapWithStrictName(), rule.getRequestHeaderMapWithRegexName());
      CookieRequestHeaderRule cookieRule = rule.getCookieRule();
      if (cookieRule != null) {
         this.addCookieRuleInlineRegexes(cookieRule);
      }
   }

   private void initRequestHeaderInlineRegexes() {
      this.addRequestHeaderInlineRegexes(
         this.defaultRequestHeadersRuleWithStrictName, this.defaultRequestHeadersRuleWithRegexName, this.internalRequestHeadersWithStrictName
      );
      this.addCookieRuleInlineRegexes(this.internalCookieRule, this.defaultCookieRule);
   }

   private void addCookieRuleInlineRegexes(CookieRequestHeaderRule... cookieRules) {
      for (CookieRequestHeaderRule cookieRule : cookieRules) {
         if (cookieRule != null) {
            this.addCookieRuleInlineRegexes(cookieRule.getCookieMapWithStrictName().values(), cookieRule.getCookieMapWithRegexName().values());
         }
      }
   }

   private void addCookieRuleInlineRegexes(Collection<ParameterRule>... paramRuleList) {
      Collection[] var2 = paramRuleList;
      int var3 = paramRuleList.length;

      for (int var4 = 0; var4 < var3; var4++) {
         for (ParameterRule paramRule : var2[var4]) {
            this.addParamRegexes(paramRule);
         }
      }
   }

   private void addRequestHeaderInlineRegexes(Map<String, HeaderRule>... requestHeadersRuleMap) {
      for (Map<String, HeaderRule> headerRuleMap : requestHeadersRuleMap) {
         for (HeaderRule headerRule : headerRuleMap.values()) {
            this.addParamRegexes(headerRule.getHeaderRule());
         }
      }
   }

   private void addAllowedServicesViaProxy(ActionRule rule) {
      List<String> allowedServices = rule.getAllowedServicesViaProxy();
      if (allowedServices == null) {
         rule.setAllowedServicesViaProxy(this.allowedServicesViaProxy);
      } else if (this.allowedServicesViaProxy != null) {
         for (String service : this.allowedServicesViaProxy) {
            if (!allowedServices.contains(service)) {
               allowedServices.add(service);
            }
         }
      }
   }

   private void addMetadataRemovalMap(ActionRule rule) {
      for (UploadFileRule fileRule : rule.getUploadFileRuleList()) {
         if (fileRule.metadataRemovalPolicyNames != null) {
            Map<String, List<String>> metadataRemovalMap = null;

            for (String name : fileRule.metadataRemovalPolicyNames) {
               MetadataRemovalPolicy metadataRemovalPolicy = this.getMetadataRemovalPolicy(name);
               if (metadataRemovalPolicy == null) {
                  logger.log(
                     Level.SEVERE, "Incorrect security configuration - \"MetadataRemovalPolicy\" is not configured for policy name :: {0}", new Object[]{name}
                  );
                  throw new IAMSecurityException("INVALID_CONFIGURATION");
               }

               if (metadataRemovalMap == null) {
                  metadataRemovalMap = new HashMap<>();
                  metadataRemovalMap.put(metadataRemovalPolicy.getType(), metadataRemovalPolicy.getExcludedFields());
               } else if (metadataRemovalMap.containsKey(metadataRemovalPolicy.getType())) {
                  List<String> excludedFields = metadataRemovalMap.get(metadataRemovalPolicy.getType());
                  excludedFields.addAll(metadataRemovalPolicy.getExcludedFields());
               } else {
                  metadataRemovalMap.put(metadataRemovalPolicy.getType(), metadataRemovalPolicy.getExcludedFields());
               }
            }

            fileRule.setMetadataRemovalMap(metadataRemovalMap);
         }
      }
   }

   private void attachRegexPatternToRequestHeaderName(Map<String, HeaderRule> requestHeaderMapWithRegexName, CookieRequestHeaderRule cookieRule) {
      if (requestHeaderMapWithRegexName != null && requestHeaderMapWithRegexName.size() > 0) {
         for (String headerNameRegex : requestHeaderMapWithRegexName.keySet()) {
            Pattern headerRegexValue = null;
            if ((headerRegexValue = this.getRegexPattern(headerNameRegex)) != null) {
               requestHeaderMapWithRegexName.get(headerNameRegex).getHeaderRule().setParamNameInRegex(headerRegexValue);
            }
         }
      }

      if (cookieRule != null) {
         for (String cookieNameRegex : cookieRule.getCookieMapWithRegexName().keySet()) {
            Pattern cookieRegexValue = null;
            if ((cookieRegexValue = this.getRegexPattern(cookieNameRegex)) != null) {
               cookieRule.getCookieMapWithRegexName().get(cookieNameRegex).setParamNameInRegex(cookieRegexValue);
            }
         }
      }
   }

   private void initURLParamInlineRegexes(ActionRule rule) {
      this.addParamRegexes(rule.getParameterRules().values());

      for (UploadFileRule fileRule : rule.getUploadFileRuleList()) {
         ParameterRule fileNameRule = fileRule.getFileNameRule();
         if (fileNameRule != null) {
            this.addParamRegexes(fileNameRule);
         }
      }
   }

   private void validateDefaultParamConfiguration(ActionRule rule) {
      for (String defaultParamName : SecurityRequestWrapper.getDefaultParameters().keySet()) {
         if (rule.getParamRuleMap().containsKey(defaultParamName)) {
            logger.log(
               Level.SEVERE,
               "Invalid Configuration :: Param : \"{0}\" is already configured as defaultparams, so it is not allowed to configure in URI : {1} ",
               new Object[]{defaultParamName, rule.getPath()}
            );
         }
      }
   }

   private void initTemplateRuleInlineRegexes() {
      for (JSONTemplateRule templateRule : this.jsonTemplateRuleMap.values()) {
         this.addParamRegexes(templateRule.getKeyValueRule().values());
         this.addParamRegexes(templateRule.getParamNameRegexKeyValueRule().values());
         this.addParamRegexes(templateRule.getJsonArrayIndexMap().values());
         if (templateRule.getJSONArrayRule() != null) {
            this.addParamRegexes(templateRule.getJSONArrayRule());
         }
      }
   }

   private void initDefaultParamInlineRegexes() {
      this.addParamRegexes(SecurityRequestWrapper.getDefaultParameters().values());
   }

   private void initOverrideAllowedDefaultParamInlineRegexes() {
      if (this.overrideAllowedDefaultParams != null) {
         this.addParamRegexes(this.overrideAllowedDefaultParams.values());
      }
   }

   private void addParamRegexes(Collection<ParameterRule> paramRules) {
      for (ParameterRule paramRule : paramRules) {
         if (paramRule.isParamNameInRegex()) {
            String paramNameRegex = paramRule.getParamName();
            Pattern regexPattern = this.getRegexPattern(paramNameRegex);
            if (regexPattern == null) {
               RegexRule regexRule = new RegexRule(paramNameRegex, paramNameRegex);
               this.regexRuleMap.put(paramNameRegex, regexRule);
               regexPattern = regexRule.getPattern();
            }

            paramRule.setParamNameInRegex(regexPattern);
            if (!this.isEnabledIndividualOccurrenceCheckForDynamicParams() && !paramRule.isMaxOccurrenceConfigured) {
               paramRule.setMaxOccurrences(this.dynamicParamsMaxOccurrenceLimit);
            }
         }

         this.addParamRegexes(paramRule);
         String dynamicTempKeyRegex = paramRule.getDynamicTemplateKeyRegex();
         if (SecurityUtil.isValid(dynamicTempKeyRegex) && this.getRegexPattern(dynamicTempKeyRegex) == null) {
            this.addRegularExpressions(dynamicTempKeyRegex, dynamicTempKeyRegex);
         }
      }
   }

   private void addParamRegexes(ParameterRule paramRule) {
      String regex = paramRule.getAllowedValueRegex();
      if (SecurityUtil.isValid(regex) && this.getRegexPattern(regex) == null) {
         this.addRegularExpressions(regex, regex);
      }
   }

   public void initXSSUtils() {
      if (this.xssUtilMap != null) {
         for (XSSUtil xssUtil : this.xssUtilMap.values()) {
            String extendsXssFilter = xssUtil.getExtendsFilter();
            if (extendsXssFilter != null) {
               XSSUtil extendsXssUtil = this.xssUtilMap.get(extendsXssFilter);
               if (extendsXssUtil != null && !extendsXssUtil.isFilterExtended()) {
                  xssUtil.extendFilterProps(extendsXssUtil);
               }
            }

            if (this.maxLogSize != -1) {
               xssUtil.setMaxLogSize(this.maxLogSize);
            }
         }
      }
   }

   private void addSafeAndDefaultResponseHeaders(ActionRule actionRule) {
      Map<String, ResponseHeaderRule> responseHeaderMap = actionRule.getResponseHeaderRules();
      List<String> excludeSafeHeaders = actionRule.getDisabledSafeHeaders();
      List<String> excludeCustomHeaders = actionRule.getDisabledHeaders();
      if (excludeSafeHeaders.size() == 0) {
         excludeSafeHeaders.addAll(this.getDefaultDisableSafeHeaders());
         if (excludeSafeHeaders.contains("all")) {
            this.disableAllSafeHeaders(excludeSafeHeaders);
         }
      }

      if (!excludeCustomHeaders.contains("all")) {
         this.mergeHeadersWithURL(this.getDefaultResponseHeaderMap(), excludeSafeHeaders, excludeCustomHeaders, responseHeaderMap);
      }

      if (!useIAM && responseHeaderMap.containsKey("X-Frame-Options") && "trusted".equalsIgnoreCase(responseHeaderMap.get("X-Frame-Options").getHeaderValue())) {
         throw new RuntimeException("X-Frame-Options - trusted is not allowed for NON IAM Services");
      } else {
         if (responseHeaderMap.containsKey("X-Frame-Options")) {
            String headerVal = StringUtil.toLowerCase(responseHeaderMap.get("X-Frame-Options").getHeaderValue());
            if (!ResponseHeader.XFRAME_OPTIONS_ZSTD_VALUES.contains(headerVal)
               && !ResponseHeader.XFRAME_OPTIONS_STD_VALUES.contains(headerVal)
               && !headerVal.startsWith("allow-from")) {
               throw new RuntimeException(
                  "X-Frame-Options - Invalid value is configured  - Allowed values : [trusted, trusted-list, trusted|trusted-list, enableontrusted, enableontrustedlist, sameorigin, deny, allow-from]"
               );
            }
         }

         this.mergeSafeHeadersWithURL("secure-headers", excludeSafeHeaders, excludeCustomHeaders, responseHeaderMap);
         if (responseHeaderMap.containsKey("Content-Type")
            && StringUtil.toLowerCase(responseHeaderMap.get("Content-Type").getHeaderValue()).startsWith("application/json")) {
            this.mergeSafeHeadersWithURL("json-headers", excludeSafeHeaders, excludeCustomHeaders, responseHeaderMap);
         }

         if (responseHeaderMap.containsKey("Content-Disposition")
            && StringUtil.toLowerCase(responseHeaderMap.get("Content-Disposition").getHeaderValue()).startsWith("attachment")) {
            this.mergeSafeHeadersWithURL("download-headers", excludeSafeHeaders, excludeCustomHeaders, responseHeaderMap);
         }
      }
   }

   private void mergeSafeHeadersWithURL(
      String key, List<String> excludeSafeHeaders, List<String> excludeCustomHeaders, Map<String, ResponseHeaderRule> urlResponseHeaderMap
   ) {
      Map<String, ResponseHeaderRule> safeResponseHeaderRules = this.safeResponseHeadersMap.get(key);
      if (safeResponseHeaderRules != null) {
         this.mergeHeadersWithURL(safeResponseHeaderRules, excludeSafeHeaders, excludeCustomHeaders, urlResponseHeaderMap);
      }
   }

   private void mergeHeadersWithURL(
      Map<String, ResponseHeaderRule> headerRules,
      List<String> excludeSafeHeaders,
      List<String> excludeCustomHeaders,
      Map<String, ResponseHeaderRule> urlResponseHeaderMap
   ) {
      for (ResponseHeaderRule headerRule : headerRules.values()) {
         if (!urlResponseHeaderMap.containsKey(headerRule.getHeaderName())
            && !excludeSafeHeaders.contains(headerRule.getHeaderName())
            && !excludeCustomHeaders.contains(headerRule.getHeaderName())) {
            urlResponseHeaderMap.put(headerRule.getHeaderName(), headerRule);
         }
      }
   }

   void disableAllSafeHeaders(List<String> excludeSafeHeaders) {
      this.disableSafeHeaders(excludeSafeHeaders, this.getSafeResponseHeaderRules("secure-headers"));
      this.disableSafeHeaders(excludeSafeHeaders, this.getSafeResponseHeaderRules("json-headers"));
      this.disableSafeHeaders(excludeSafeHeaders, this.getSafeResponseHeaderRules("download-headers"));
   }

   private void disableSafeHeaders(List<String> excludeSafeHeaders, Collection<ResponseHeaderRule> safeResponseHeaderRules) {
      for (ResponseHeaderRule headerRule : safeResponseHeaderRules) {
         if (!excludeSafeHeaders.contains(headerRule.getHeaderName())) {
            excludeSafeHeaders.add(headerRule.getHeaderName());
         }
      }
   }

   public Collection<XSSUtil> getXSSUtils() {
      return this.xssUtilMap != null ? this.xssUtilMap.values() : null;
   }

   public void addRegularExpressions(Properties prop) {
      this.addRegularExpressions(prop, null);
   }

   public void addRegularExpressions(Properties prop, String fileName) {
      boolean loadCommonRegexes = commonRegexRuleMap.isEmpty() && "security-common.xml".equals(fileName);

      for (Entry entry : prop.entrySet()) {
         String name = (String)entry.getKey();
         String value = (String)entry.getValue();
         RegexRule rule = new RegexRule(name, value);
         this.regexRuleMap.put(name, rule);
         if (loadCommonRegexes) {
            commonRegexRuleMap.put(name, rule);
         }
      }
   }

   void addRegularExpressions(List<RegexRule> regexRules, String fileName) {
      boolean loadCommonRegexes = commonRegexRuleMap.isEmpty() && "security-common.xml".equals(fileName);

      for (RegexRule rule : regexRules) {
         this.regexRuleMap.put(rule.getName(), rule);
         if (loadCommonRegexes) {
            commonRegexRuleMap.put(rule.getName(), rule);
         }
      }
   }

   public void addRegularExpressions(String name, String pattern) {
      this.regexRuleMap.put(name, new RegexRule(name, pattern));
   }

   public void addProperties(Properties prop) {
      this.addProperties(prop, null);
   }

   void addProperties(Properties prop, String category) {
      if (prop != null) {
         for (String key : prop.keySet()) {
            this.properties.put(key, prop.getProperty(key));
         }
      }
   }

   public void addParamGroupRule(String groupName, List<ParameterRule> paramRules, List<OrCriteriaRule> criteriaRules, String tagName) {
      boolean isParamConfig = "param".equals(tagName);
      Map<String, List<ParameterRule>> paramGroupRuleMap = isParamConfig ? this.paramGroupRuleMap : this.jsonKeyGroupRuleMap;
      if (paramRules != null) {
         if (paramGroupRuleMap.containsKey(groupName)) {
            throw new RuntimeException((isParamConfig ? "Param" : "JsonKey") + "-group rule '" + groupName + "' is already defined");
         }

         paramGroupRuleMap.put(groupName, paramRules);
      }

      if (criteriaRules != null) {
         Map<String, List<OrCriteriaRule>> criteriaRuleMap = null;
         if (isParamConfig) {
            if (this.paramGroupCriteriaRuleMap == null) {
               this.paramGroupCriteriaRuleMap = new HashMap<>();
            }

            criteriaRuleMap = this.paramGroupCriteriaRuleMap;
         } else {
            if (this.jsonKeyGroupCriteriaRuleMap == null) {
               this.jsonKeyGroupCriteriaRuleMap = new HashMap<>();
            }

            criteriaRuleMap = this.jsonKeyGroupCriteriaRuleMap;
         }

         criteriaRuleMap.put(groupName, criteriaRules);
      }
   }

   public List<ParameterRule> getParamGroupRules(String paramGroupName) {
      return this.paramGroupRuleMap.get(paramGroupName);
   }

   public List<ParameterRule> getJSONKeyGroupRules(String keyGroupName) {
      return this.jsonKeyGroupRuleMap.get(keyGroupName);
   }

   public List<OrCriteriaRule> getParamGroupCriteriaRules(String paramGroupName) {
      return this.paramGroupCriteriaRuleMap != null && this.paramGroupCriteriaRuleMap.containsKey(paramGroupName)
         ? this.paramGroupCriteriaRuleMap.get(paramGroupName)
         : null;
   }

   public List<OrCriteriaRule> getJSONKeyGroupCriteriaRules(String keyGroupName) {
      return this.jsonKeyGroupCriteriaRuleMap != null && this.jsonKeyGroupCriteriaRuleMap.containsKey(keyGroupName)
         ? this.jsonKeyGroupCriteriaRuleMap.get(keyGroupName)
         : null;
   }

   void addOverrideAllowedDefaultParameter(String paramName, ParameterRule paramRule) {
      if (this.overrideAllowedDefaultParams == null) {
         this.overrideAllowedDefaultParams = new HashMap<>();
      }

      if (this.overrideAllowedDefaultParams.containsKey(paramName)) {
         throw new RuntimeException("Invalid Configuration :: DefaultParam '" + paramName + "' is already defined ");
      } else {
         this.overrideAllowedDefaultParams.put(paramName, paramRule);
      }
   }

   public Map<String, ParameterRule> getOverrideAllowedDefaultParameters() {
      return this.overrideAllowedDefaultParams;
   }

   public void addJSONTemplateRule(Element element, JSONTemplateRule parentJSONTemplatesRule) {
      JSONTemplateRule jsonTemplateRule = new JSONTemplateRule(element);
      jsonTemplateRule.initializeParentVariables(parentJSONTemplatesRule);
      jsonTemplateRule.initializeJSONKeyGroup(this.jsonKeyGroupRuleMap, this.jsonKeyGroupCriteriaRuleMap);
      if (this.jsonTemplateRuleMap.containsKey(jsonTemplateRule.getName())) {
         throw new RuntimeException("Invalid Configuration :: JSON Template rule '" + jsonTemplateRule.getName() + "' is already defined");
      } else {
         this.jsonTemplateRuleMap.put(jsonTemplateRule.getName(), jsonTemplateRule);
      }
   }

   public void addURLValidatorRule(Element urlValidatorElement, URLValidatorRule parentUrlValidatorsRule) {
      URLValidatorRule urlValidatorRule = new URLValidatorRule(urlValidatorElement);
      if (this.urlValidatorRuleMap.containsKey(urlValidatorRule.getName())) {
         throw new RuntimeException("Invalid Configuration :: URL-Validator rule '" + urlValidatorRule.getName() + "' is already defined");
      } else {
         urlValidatorRule.initializeParentVariables(parentUrlValidatorsRule);
         urlValidatorRule.createZsecURLValidatorInstance();
         this.urlValidatorRuleMap.put(urlValidatorRule.getName(), urlValidatorRule);
      }
   }

   public URLValidatorRule getURLValidatorRule(String name) {
      return this.urlValidatorRuleMap.get(name);
   }

   public JSONTemplateRule getJSONTemplateRule(String name) {
      return this.jsonTemplateRuleMap.get(name);
   }

   protected void addTemplateRule(Element templateElement) {
      TemplateRule templateObject = new TemplateRule(templateElement);
      if (this.templateRuleMap.containsKey(templateObject.getTemplateName())) {
         throw new RuntimeException("Invalid Configuration :: Template rule '" + templateObject.getTemplateName() + "' is already defined");
      } else {
         this.templateRuleMap.put(templateObject.getTemplateName(), templateObject);
      }
   }

   public Map<String, TemplateRule> getTemplateRuleMap() {
      return this.templateRuleMap;
   }

   public TemplateRule getTemplateRule(String templatename) {
      return this.templateRuleMap.get(templatename);
   }

   public boolean isAllowedUserAgent(String browser, int version) {
      if (this.allowedUserAgentVersions != null && this.allowedUserAgentVersions.containsKey(browser)) {
         int configuredVersion = this.allowedUserAgentVersions.get(browser);
         if (configuredVersion > version) {
            return false;
         }
      }

      return true;
   }

   public void addContentTypes(Properties prop) {
      for (String key : prop.keySet()) {
         if (this.contentTypes.get(key) != null) {
            throw new RuntimeException("Duplicate content-type found. The content-type rule: '" + key + "' is already defined in another security.xml file");
         }

         this.contentTypes.put(key, Pattern.compile(prop.getProperty(key)));
      }
   }

   public void addContentTypesXSS(Properties prop) {
      for (String key : prop.keySet()) {
         this.contentTypesXSS.put(key, prop.getProperty(key));
      }
   }

   List<String> getDefaultSecretRequestHeaders() {
      return this.defaultSecretRequestHeaderNames;
   }

   Map<String, HeaderRule> getDefaultRequestHeadersRuleWithRegexName() {
      return this.defaultRequestHeadersRuleWithRegexName;
   }

   Map<String, HeaderRule> getDefaultRequestHeadersRuleWithStrictName() {
      return this.defaultRequestHeadersRuleWithStrictName;
   }

   HeaderRule getDefaultRequestHeaderRuleWithStrictName(String headerName) {
      return this.defaultRequestHeadersRuleWithStrictName.get(headerName);
   }

   HeaderRule getDefaultRequestHeaderRuleWithRegexName(String headerName) {
      return this.defaultRequestHeadersRuleWithRegexName.get(headerName);
   }

   Map<String, HeaderRule> getInternalRequestHeaders() {
      return this.internalRequestHeadersWithStrictName;
   }

   List<String> getInternalSecretRequestHeaders() {
      return this.internalSecretRequestHeaderNames;
   }

   List<ParameterRule> getPartialMaskingInternalReqHeaderRules() {
      return this.partialMaskingInternalReqHeaderRules;
   }

   public Map<String, HeaderRule> getDefaultRequestHeadersMapWithRegexNameForAnalysis() {
      return Collections.unmodifiableMap(this.defaultRequestHeadersRuleWithRegexName);
   }

   public Map<String, HeaderRule> getDefaultRequestHeadersMapWithStrictNameForAnalysis() {
      return Collections.unmodifiableMap(this.defaultRequestHeadersRuleWithStrictName);
   }

   public List<BlacklistRule> getRequestHeaderBlacklistRules() {
      if (this.blacklistedRequestHeaderRules == null) {
         this.blacklistedRequestHeaderRules = new ArrayList<>();
      }

      return this.blacklistedRequestHeaderRules;
   }

   public Pattern getContentTypes(String name) {
      return this.contentTypes.get(name);
   }

   public String getContentTypesXSS(String name) {
      return this.contentTypesXSS.get(name);
   }

   public RegexRule getRegexRule(String regexName) {
      return this.regexRuleMap.get(regexName);
   }

   public static RegexRule getCommonRegexRule(String regexName) {
      return commonRegexRuleMap.get(regexName);
   }

   public Pattern getRegexPattern(String regexName) {
      RegexRule rule = this.regexRuleMap.get(regexName);
      return rule != null ? rule.getPattern() : null;
   }

   public static Pattern getCommonRegexPattern(String regexName) {
      RegexRule rule = commonRegexRuleMap.get(regexName);
      return rule != null ? rule.getPattern() : null;
   }

   public Collection<URLRule> getAllURLRule() {
      if (this.allUrlRules.isEmpty()) {
         this.allUrlRules = new HashMap<>(this.urlRuleMap);

         for (URLRule rule : this.urlPatternRuleMap.values()) {
            this.allUrlRules.put(rule.getUrl(), rule);
         }
      }

      return this.allUrlRules.values();
   }

   public Map<String, URLRule> getURLRuleMap() {
      return this.urlRuleMap;
   }

   public Map<Pattern, URLRule> getURLPatternRuleMap() {
      return this.urlPatternRuleMap;
   }

   public Map<String, ProxyURL> getProxyURLsMap() {
      return this.proxyURLs;
   }

   public Map<Pattern, ProxyURL> getProxyURLPatternsMap() {
      return this.proxyURLPatterns;
   }

   public List<ProxyURL> getAllProxyURLs() {
      if (this.allProxyURLRules.isEmpty()) {
         this.allProxyURLRules.addAll(this.proxyURLs.values());
         this.allProxyURLRules.addAll(this.proxyURLPatterns.values());
      }

      return this.allProxyURLRules;
   }

   public URLRule getURLRuleForInit(String url) {
      URLRule uRule = this.urlRuleMap.get(url);
      if (uRule != null) {
         return uRule;
      } else {
         for (Entry<Pattern, URLRule> entrySet : this.urlPatternRuleMap.entrySet()) {
            Pattern urlPattern = entrySet.getKey();
            if (urlPattern.pattern().equals(url)) {
               return entrySet.getValue();
            }
         }

         return null;
      }
   }

   public URLRule getURLRule(String url) {
      URLRule uRule = this.urlRuleMap.get(url);
      if (uRule != null) {
         return uRule;
      } else {
         for (Entry<Pattern, URLRule> entrySet : this.urlPatternRuleMap.entrySet()) {
            Pattern urlPattern = entrySet.getKey();
            if (SecurityUtil.matchPattern(url, urlPattern, patternMatcherTimeOutInMillis, patternMatcherMaxIterationCount)) {
               return entrySet.getValue();
            }
         }

         return null;
      }
   }

   ActionRule getActionRuleByQueryString(HttpServletRequest request, String queryString) {
      ActionRule actionRule = null;
      String uri = SecurityUtil.getRequestURIForURLRuleLookup(request, this);
      URLRule urlRule = this.getURLRule(uri);
      if (urlRule != null) {
         String operationParamValue = "ZSEC_DEFAULT_OPERATION_VALUE";
         if (queryString != null && urlRule.getActionParamName() != null) {
            for (String param : queryString.split("&")) {
               String[] paramNameValuePair = param.split("=", 2);
               if (urlRule.getActionParamName().equals(paramNameValuePair[0])) {
                  operationParamValue = paramNameValuePair.length > 1
                     ? SecurityUtil.decode(paramNameValuePair[1], request.getCharacterEncoding())
                     : operationParamValue;
                  break;
               }
            }
         }

         actionRule = this.getURLActionRule(uri, SecurityUtil.getRequestMethodForActionRuleLookup(request), operationParamValue);
      }

      return actionRule;
   }

   ActionRule getActionRule(SecurityRequestWrapper securedRequest) {
      Object actionRuleObj = securedRequest.getAttribute("urlrule");
      if (actionRuleObj != null) {
         return (ActionRule)actionRuleObj;
      } else {
         ActionRule actionRule = null;
         String uri = SecurityUtil.getRequestURIForURLRuleLookup(securedRequest, this);
         URLRule urlRule = this.getURLRule(uri);
         if (urlRule != null) {
            String method = SecurityUtil.getRequestMethodForActionRuleLookup(securedRequest);
            if (this.isWebhookURL(urlRule, method, securedRequest)) {
               method = "POST";
            }

            String[] operationParamValues = securedRequest.getOperationParameterValues(urlRule.getActionParamName());
            if (operationParamValues == null) {
               actionRule = this.getURLActionRule(uri, method, "ZSEC_DEFAULT_OPERATION_VALUE");
            } else if (operationParamValues.length == 1) {
               actionRule = this.getURLActionRule(uri, method, operationParamValues[0]);
            }
         }

         return actionRule;
      }
   }

   protected ActionRule getURLActionRule(SecurityRequestWrapper securedRequest, URLRule urlRule) {
      String method = SecurityUtil.getRequestMethodForActionRuleLookup(securedRequest);
      String operationParamName = urlRule.getActionParamName();
      String operationParamValue = "ZSEC_DEFAULT_OPERATION_VALUE";
      Map<String, Map<String, ActionRule>> actionRuleLookupMap = urlRule.getActionRuleLookupMap();
      if (this.isWebhookURL(urlRule, method, securedRequest)) {
         method = "POST";
      }

      if (actionRuleLookupMap.containsKey(method)) {
         Map<String, ActionRule> actionRuleLookupInnerMap = actionRuleLookupMap.get(method);
         if (SecurityUtil.isValid(operationParamName)) {
            String[] operationParamValues = securedRequest.getOperationParameterValues(operationParamName);
            if (operationParamValues != null) {
               if (operationParamValues.length > 1) {
                  logger.log(
                     Level.SEVERE,
                     "The parameter \"{0}\" for the URL \"{1}\" is more than the maximum occurances configured in the param rule :\n {2}",
                     new Object[]{operationParamName, securedRequest.getRequestURI(), urlRule.toString()}
                  );
                  throw new IAMSecurityException(
                     "MORE_THAN_MAX_OCCURANCE",
                     securedRequest.getRequestURI(),
                     securedRequest.getRemoteAddr(),
                     securedRequest.getHeader("Referer"),
                     operationParamName,
                     operationParamValues.length
                  );
               }

               securedRequest.addValidatedParameter(operationParamName);
               operationParamValue = SecurityUtil.isValid(operationParamValues[0]) ? operationParamValues[0] : operationParamValue;
            }
         }

         if (actionRuleLookupInnerMap.containsKey(operationParamValue)) {
            return actionRuleLookupInnerMap.get(operationParamValue);
         }

         if (SecurityUtil.isValid(operationParamName)) {
            String opException = operationParamValue.equals("ZSEC_DEFAULT_OPERATION_VALUE") ? "URL_ACTION_PARAM_MISSING" : "URL_RULE_NOT_CONFIGURED";
            if (this.followServletStdForUrlPath() == SecurityFilterProperties.FollowServletStdMode.ENFORCEMENT) {
               logger.log(
                  Level.SEVERE,
                  "URL rule is not configured for the standard request path : {0} , method : {1} , operation param : {2}, operation value : {3} with request URI: {4}",
                  new Object[]{
                     urlRule.getUrl(),
                     method,
                     operationParamName,
                     operationParamValue.equals("ZSEC_DEFAULT_OPERATION_VALUE") ? "" : operationParamValue,
                     securedRequest.getRequestURI()
                  }
               );
            }

            throw new IAMSecurityException(
               opException,
               securedRequest.getRequestURI(),
               securedRequest.getRemoteAddr(),
               securedRequest.getHeader("Referer"),
               operationParamName,
               operationParamValue
            );
         }
      } else if (!this.isRequestOptionsEnabled() || !"OPTIONS".equals(method)) {
         logger.log(
            Level.SEVERE,
            "Invalid Method Exception :: Accessed Method : {0}, Request URI : {1}, Configured Path : {2}",
            new Object[]{method, securedRequest.getRequestURI(), urlRule.getUrl()}
         );
         throw new IAMSecurityException(
            "INVALID_METHOD", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer"), method
         );
      }

      return null;
   }

   private boolean isWebhookURL(URLRule urlRule, String method, SecurityRequestWrapper securedRequest) {
      return urlRule.isWebhookAccessllowed()
         && urlRule.getAllowedMethodsInWebhook().contains(method)
         && this.isAuthenticationProviderConfigured()
         && this.getAuthenticationProvider().isValidWebhookRequest(securedRequest);
   }

   protected ActionRule getURLActionRule(String uri, String requestMethod, String operationValue) {
      URLRule urlRule = this.getURLRule(uri);
      return urlRule != null ? urlRule.getActionRule(requestMethod, operationValue) : null;
   }

   private String substitutePlaceHolders(String value, boolean isCSPHeader) {
      int startLoc = 0;

      while ((startLoc = value.indexOf("${", startLoc)) != -1) {
         int endLoc = value.substring(startLoc).indexOf(125);
         if (endLoc == -1) {
            throw new RuntimeException("Invalid URI/CSP configuration :: Placeholder is not closed properly in the value : " + value);
         }

         endLoc += startLoc;
         String placeholder = value.substring(startLoc + 2, endLoc);
         String actualStr;
         if (isCSPHeader) {
            if (placeholder.equals("report_uri") || placeholder.equals("csp_nonce")) {
               startLoc = endLoc;
               continue;
            }

            actualStr = Configuration.getString(placeholder);
            if (!SecurityUtil.isValid(actualStr)) {
               throw new RuntimeException("Invalid CSP Configuration : SAS configuration not found for the name : " + placeholder);
            }
         } else {
            Pattern regexPattern = this.getRegexPattern(placeholder);
            if (!SecurityUtil.isValid(regexPattern)) {
               throw new RuntimeException("Invalid URI Path-Regex Configuration :: No regex configuration found for the name : " + placeholder);
            }

            actualStr = regexPattern.pattern();
         }

         value = value.replace("${" + placeholder + "}", actualStr);
         startLoc += actualStr.length();
      }

      if (!isCSPHeader) {
         value = value.replaceAll("\\\\\\$", "\\$");
         value = value.replaceAll("\\\\\\{", "\\{");
         value = value.replaceAll("\\\\\\}", "\\}");
      }

      return value;
   }

   protected void resolveResponseHeaderValue(ResponseHeaderRule rule) {
      String headerValue = rule.getHeaderValue();
      if (headerValue.contains("${")) {
         headerValue = this.substitutePlaceHolders(headerValue, true);
         rule.setHeaderValue(headerValue);
      }
   }

   protected void addURLRule(Element element, ActionRule urlsActionRule) {
      String url = ActionRule.getURLAttribute(element, "path");
      if (url != null && !"".equals(url)) {
         if (!urlsActionRule.parseRequestBody()) {
            logger.log(
               Level.SEVERE, "Attribute \"parse-request-body\" is not allowed at <urls> level, it is only allowed at <url.. > level, URL Path: {0}", url
            );
            throw new IAMSecurityException("INVALID_CONFIGURATION");
         } else if (urlsActionRule.dynamicParseRequestBody()) {
            logger.log(
               Level.SEVERE,
               "Attribute \"dynamic-parse-request-body\" is not allowed at <urls> level, it is only allowed at <url.. > level, URL Path: {0}",
               url
            );
            throw new IAMSecurityException("INVALID_CONFIGURATION");
         } else if (SecurityUtil.isValid(element.getAttribute("prefix"))) {
            logger.log(Level.SEVERE, " \"prefix\" attribute is not allowed at <url path=\"{0}\" > , \"prefix\" is only allowed with <urls .. >  ", url);
            throw new IAMSecurityException("INVALID_CONFIGURATION");
         } else {
            String urlPrefix = urlsActionRule.getPrefix();
            if (SecurityUtil.isValid(urlPrefix)) {
               url = urlPrefix + url;
            }

            url = this.substitutePlaceHolders(url, false);
            String method = StringUtil.toUpperCase(SecurityUtil.getValidValue(ActionRule.getURLAttribute(element, "method"), "GET"));
            String operationParamName = SecurityUtil.getValidValue(ActionRule.getURLAttribute(element, "operation-param"), null);
            String operationParamValue = SecurityUtil.getValidValue(ActionRule.getURLAttribute(element, "operation-value"), "ZSEC_DEFAULT_OPERATION_VALUE");
            URLRule urlRule = this.getURLRuleForInit(url);
            if (urlRule == null) {
               boolean inRegex = "true".equals(ActionRule.getURLAttribute(element, "path-regex"));
               if (!inRegex) {
                  String urlType = ActionRule.getURLAttribute(element, "url-type");
                  inRegex = "dynamic".equals(urlType) || "multiple".equals(urlType) || url.indexOf("*") > -1 || url.indexOf("[") > -1 || url.indexOf("(") > -1;
               }

               urlRule = new URLRule(url, operationParamName, inRegex, ActionRule.getURLAttribute(element, "redirect"));
               this.addURLRule(url, urlRule);
            } else {
               if (this.isURLActionRuleExists(url, method, operationParamValue)) {
                  if (urlRule.getActionParamName() == null) {
                     throw new RuntimeException("Invalid security configuration - URL conflicts :: URL path '" + url + "' already exists");
                  }

                  throw new RuntimeException(
                     "Invalid security configuration - URL conflicts :: operation-value '" + operationParamValue + "' already exists for the url " + url
                  );
               }

               if (SecurityUtil.isValid(operationParamName)) {
                  if (!SecurityUtil.isValid(urlRule.getActionParamName())) {
                     urlRule.setActionParamName(operationParamName);
                  } else if (!operationParamName.equals(urlRule.getActionParamName())) {
                     throw new RuntimeException(
                        "Invalid security configuration : Multiple Action param name not allowed for the URL  "
                           + url
                           + "  Existing operation-param : "
                           + urlRule.getActionParamName()
                           + " , New operation-param : "
                           + operationParamName
                     );
                  }
               }
            }

            String[] opParamValues = operationParamValue.split(",");

            for (String opParamValue : opParamValues) {
               opParamValue = opParamValue.trim();

               for (String c_method : method.split(",")) {
                  c_method = c_method.trim();
                  if (!requestMethod.contains(c_method)) {
                     throw new RuntimeException("Invalid method Configured for the url = " + url + " and method name is = " + c_method);
                  }

                  element.setAttribute("method", c_method);
                  element.setAttribute("operation-param", operationParamName);
                  element.setAttribute("operation-value", opParamValue);
                  ActionRule actionRule = this.getSecurityProvider().getActionRule(this, element);
                  actionRule.setRegexSubstitutedPath(url);
                  actionRule.initializeParentVariables(urlsActionRule);
                  if (!this.dbCacheForServiceScopeThrottles && actionRule.dbCacheForServiceScopeThrottles) {
                     this.dbCacheForServiceScopeThrottles = true;
                  }

                  actionRule.initializeParamGroups(urlsActionRule);
                  if (actionRule.isWebhookAccessAllowed()) {
                     boolean isInvalidConfig = false;
                     if (!"POST".equalsIgnoreCase(c_method)) {
                        throw new RuntimeException("Invalid method Configured for the url = " + url + " and method name is = " + c_method);
                     }

                     if (!actionRule.isAuthenticationRequired()) {
                        isInvalidConfig = true;
                     } else if (!"CREATE".equalsIgnoreCase(actionRule.getOperationType())) {
                        isInvalidConfig = true;
                     } else if (!SecurityUtil.isValidList(actionRule.getOAuthScopeList()) && !SecurityUtil.isValidList(actionRule.getOrgOAuthScopeList())) {
                        isInvalidConfig = true;
                     }

                     if (isInvalidConfig) {
                        throw new RuntimeException("Invalid Configuration for the url = " + url);
                     }

                     urlRule.setAccessMethodForWebhook(actionRule.isWebhookAccessAllowed(), actionRule.getAccessMethodsForWebhook());
                  }

                  urlRule.addActionRule(c_method, opParamValue, actionRule);
               }
            }
         }
      } else {
         throw new RuntimeException("Attribute PATH not specifed in the URL element : " + element);
      }
   }

   private boolean isURLActionRuleExists(String url, String method, String operationParamValue) {
      URLRule urlRule = this.getURLRuleForInit(url);
      if (urlRule == null) {
         return false;
      } else {
         ActionRule actionRule = null;

         for (String opParamValue : operationParamValue.split(",")) {
            for (String c_method : method.split(",")) {
               actionRule = urlRule.getActionRule(c_method, opParamValue.trim());
               if (actionRule != null) {
                  return true;
               }
            }
         }

         return false;
      }
   }

   public static SecurityFilterProperties getInstance(HttpServletRequest request) {
      String contextPath = SecurityUtil.getContextPath(request);
      return FILTER_INSTANCES.containsKey(contextPath) ? FILTER_INSTANCES.get(contextPath) : FILTER_INSTANCES.get(contextPath + File.separator);
   }

   public static SecurityFilterProperties getInstance(String webContext) {
      if (FILTER_INSTANCES.containsKey(webContext)) {
         return FILTER_INSTANCES.get(webContext);
      } else if (FILTER_INSTANCES.containsKey(webContext + File.separator)) {
         return FILTER_INSTANCES.get(webContext + File.separator);
      } else {
         webContext = File.separator + webContext;

         for (Entry<String, SecurityFilterProperties> next : FILTER_INSTANCES.entrySet()) {
            String contextPath = next.getKey();
            if (contextPath.endsWith(webContext) || contextPath.endsWith(webContext + File.separator)) {
               return next.getValue();
            }
         }

         return null;
      }
   }

   public void setCSRFCookie(boolean set) {
      this.setCSRFCookie = set;
   }

   public boolean isSetCSRFCookie() {
      return this.setCSRFCookie;
   }

   public boolean isTrustedScriptEnabled() {
      return this.isTrustedScriptEnabled;
   }

   public int getUploadFileRuleReadTimeOut() {
      return this.uploadFileRuleReadTimeOut;
   }

   public int getUploadFileRuleConnectionTimeOut() {
      return this.uploadFileRuleConnectionTimeOut;
   }

   public boolean isIgnoreEmptyFile() {
      return this.ignoreEmptyFile;
   }

   public static boolean containsFilterInstance(String contextPath) {
      return FILTER_INSTANCES.containsKey(contextPath);
   }

   public static void addFilterInstance(String contextPath, SecurityFilterProperties sfp) {
      FILTER_INSTANCES.put(contextPath, sfp);
   }

   public static int getProxyConnectionTimeOut() {
      return proxyConnectTimeOut;
   }

   public static int getProxyReadTimeOut() {
      return proxyReadTimeOut;
   }

   public boolean isReadOnlyMode() {
      String appReadOnlyMode = System.getProperty("app.readonly.mode");
      return appReadOnlyMode != null ? "true".equalsIgnoreCase(appReadOnlyMode) : this.enableReadOnlyMode;
   }

   public boolean isSendErrorEnabled() {
      return this.enableResponseSendError;
   }

   public long getLastUpdatedTime() {
      return this.lastUpdatedTime;
   }

   static PrivateKey getPrivateKey() {
      return iscPrivateKey;
   }

   static String getSignatureGenerationAlgorithm() {
      return signatureGenerationAlgorithm;
   }

   static String getSignatureVerificationAlgorithm() {
      return signatureVerificationAlgorithm;
   }

   static PrivateKey getInterDCPrivateKey() {
      return interDCPrivateKey;
   }

   long getISCSignatureExpiryTime() {
      return this.iscSignatureExpiryTime;
   }

   public static String getServiceName() {
      return serviceName;
   }

   public boolean isAuthCSRFDisabled() {
      return this.disableAuthCSRF;
   }

   public boolean isRequestOptionsEnabled() {
      return this.enableRequestOptions;
   }

   public boolean isCSRFMigrationEnabled() {
      return this.enableCSRFMigration;
   }

   public boolean isAuthenticationProviderConfigured() {
      return this.authProvider != null;
   }

   public Authenticator getAuthenticationProvider() {
      return this.authProvider;
   }

   public Object getSASConfigProvider() {
      return this.sasConfigProviderClass;
   }

   public List<File> getSecurityConfigFiles() {
      return this.securityFiles;
   }

   public static Set<String> getServiceWebContexts() {
      return FILTER_INSTANCES.keySet();
   }

   public boolean isSecretParamLoggingMasked() {
      return this.maskSecretParamLogging;
   }

   public boolean isCSRFCheckDisabledForGetApi() {
      return this.disableGetApiCSRFCheck;
   }

   public Collection<ResponseHeaderRule> getSafeResponseHeaderRules(String headerGroupname) {
      Map<String, ResponseHeaderRule> safeResponseHeaderRules = this.safeResponseHeadersMap.get(headerGroupname);
      return safeResponseHeaderRules != null ? safeResponseHeaderRules.values() : null;
   }

   void addSafeResponseHeaderRule(String key, Map<String, ResponseHeaderRule> responseHeaderRuleMap) {
      if (!this.safeResponseHeadersMap.containsKey(key)) {
         this.safeResponseHeadersMap.put(key, responseHeaderRuleMap);
      } else {
         logger.log(Level.WARNING, "Safe Response Headers - \"{0}\" is already defined ", new Object[]{key});
      }
   }

   public void addDefaultResponseHeaderRule(ResponseHeaderRule responseHeaderRule) {
      this.defaultResponseHeaderMap.put(responseHeaderRule.getHeaderName(), responseHeaderRule);
   }

   public Collection<ResponseHeaderRule> getDefaultResponseHeaderRules() {
      return this.defaultResponseHeaderMap.values();
   }

   public Map<String, ResponseHeaderRule> getDefaultResponseHeaderMap() {
      return this.defaultResponseHeaderMap;
   }

   public List<String> getDefaultDisableSafeHeaders() {
      return this.defaultDisableSafeHeaders;
   }

   public void setContentTypeDetection(String contentTypeDetection) {
      this.contentTypeDetection = contentTypeDetection;
   }

   public String getContentTypeDetectOption() {
      return this.contentTypeDetection;
   }

   public boolean isLogResponseEnabled() {
      return this.logResponse;
   }

   public Pattern getExcludeURLsInLogResponse() {
      return this.excludedURLsInLogResponse;
   }

   public Schema getXMLSchema(String root) {
      return this.xmlSchemaMap.get(root);
   }

   public Map<String, Schema> getXMLSchemas() {
      return this.xmlSchemaMap;
   }

   void addXMLSchema(String root, Schema schema) {
      if (!this.xmlSchemaMap.containsKey(root)) {
         this.xmlSchemaMap.put(root, schema);
      } else {
         throw new RuntimeException("XML Root element name '" + root + "' is already defined in Schema");
      }
   }

   void addXMLSchemaFilterElements(String root, Collection<XSDElementRule> elementsList) {
      if (elementsList.size() > 0 && !this.xmlSchemaFilterElementsMap.containsKey(root)) {
         this.xmlSchemaFilterElementsMap.put(root, elementsList);
      }
   }

   public Collection<XSDElementRule> getXMLSchemaFilterElements(String root) {
      return this.xmlSchemaFilterElementsMap.get(root);
   }

   void disableDefaultSafeHeaders(String disableSafeheaders) {
      if (SecurityUtil.isValid(disableSafeheaders)) {
         String[] excludeHeaders = disableSafeheaders.split(",");
         if (disableSafeheaders.contains("all") && excludeHeaders.length > 1) {
            throw new RuntimeException("disable-safe-headers=\"all\"  with comma separated values not allowed  \n");
         }

         for (String excludeHeader : excludeHeaders) {
            this.defaultDisableSafeHeaders.add(excludeHeader.trim());
         }
      }
   }

   private void addAuthCommonConfigurationFiles() throws Exception {
      String confDirPath = SecurityUtil.getSecurityConfigurationDir() + File.separator;

      for (String fileName : this.authProvider.getAuthCommonConfigurationFiles()) {
         if ("security-development.xml".equals(fileName)) {
            throw new RuntimeException(
               "The authentication configuration file with the name 'security-development.xml' is not allowed for security reason. Please change the file name."
            );
         }

         if (!fileName.startsWith("security")) {
            logger.log(Level.SEVERE, "The name of the Security file should only start with \"security\". \"{0}\" is not allowed", fileName);
            throw new IAMSecurityException("The name of the Security file should only start with \"security\"");
         }

         File file = new File(confDirPath + fileName);
         RuleSetParser.initSecurityRules(this, file);
         this.securityFiles.add(file);
      }
   }

   public List<String> getURIPrefixToRemove() {
      return this.ignoreURIPrefixList;
   }

   public CookieRequestHeaderRule getDefaultCookieRule() {
      return this.defaultCookieRule;
   }

   void setDefaultCookieRule(CookieRequestHeaderRule defaultCookieRule) {
      if (this.defaultCookieRule != null) {
         this.defaultCookieRule.getCookieMapWithStrictName().putAll(defaultCookieRule.getCookieMapWithStrictName());
         this.defaultCookieRule.getCookieMapWithRegexName().putAll(defaultCookieRule.getCookieMapWithRegexName());
      } else {
         this.defaultCookieRule = defaultCookieRule;
      }
   }

   public void setInternalCookieRule(CookieRequestHeaderRule cookieRule) {
      if (this.internalCookieRule != null) {
         this.internalCookieRule.getCookieMapWithStrictName().putAll(cookieRule.getCookieMapWithStrictName());
         this.internalCookieRule.getCookieMapWithRegexName().putAll(cookieRule.getCookieMapWithRegexName());
      } else {
         this.internalCookieRule = cookieRule;
      }
   }

   public UserAgentRequestHeaderRule getDefaultUserAgentRule() {
      return this.defaultUserAgentRule;
   }

   void setDefaultUserAgentRule(UserAgentRequestHeaderRule defaultUserAgentRule) {
      this.defaultUserAgentRule = defaultUserAgentRule;
   }

   public List<String> getBlockedMethods() {
      return this.blockedMethods;
   }

   boolean disableISCSignature() {
      String disableISC = System.getProperty("disable.isc.signature");
      return Boolean.valueOf(disableISC);
   }

   void addProxyPolicy(String allowedServices) {
      if (SecurityUtil.isValid(allowedServices)) {
         this.allowedServicesViaProxy = SecurityUtil.getStringAsList(allowedServices, ",");
      }
   }

   public String getLoginPage() {
      return this.loginPage;
   }

   /** @deprecated */
   public Parser getUserAgentParser() {
      return SecurityUtil.getUserAgentParser();
   }

   public boolean isAppSenseEnabled() {
      return this.enableAppSense && !this.developmentMode;
   }

   void addXMLSchemaRule(String name, XMLSchemaRule schemaRule) {
      if (this.xmlSchemaRuleMap == null) {
         this.xmlSchemaRuleMap = new HashMap<>();
      }

      if (this.xmlSchemaRuleMap.containsKey(name)) {
         throw new RuntimeException("XML Schema rule already defined for : '" + name + "' and SchemaRule : " + schemaRule.toString());
      } else {
         this.xmlSchemaRuleMap.put(name, schemaRule);
      }
   }

   public XMLSchemaRule getXMLSchemaRule(String name) {
      return this.xmlSchemaRuleMap != null ? this.xmlSchemaRuleMap.get(name) : null;
   }

   public void addPlugin(SFCorePlugin plugin) {
      if (this.plugins == null) {
         this.plugins = new ArrayList<>();
      }

      this.plugins.add(plugin);
   }

   public List<SFCorePlugin> getPlugins() {
      return this.plugins;
   }

   public boolean pushSecurityException() {
      return this.pushError;
   }

   public static String getContextName() {
      return contextName;
   }

   public boolean isEnabledSecretParamLoggingMask() {
      return this.enableSecretParamLoggingMask;
   }

   public boolean isEnabledPiiDetector() {
      return this.enablePiiDetector;
   }

   public AntiMalwareClientProvider getAntiMalwareClientProvider() {
      if (this.agentProxy != null) {
         if (this.agentProxy.getAVServer() == null) {
            if (this.agentProxy.getAMWClientProvider() != null) {
               this.agentProxy.setAMWClient(null);
               this.avRemoteConfig = null;
            }
         } else {
            if (this.agentProxy.getAMWClientProvider() == null) {
               this.avRemoteConfig = null;
               this.setAMWClient();
            }

            if (this.agentProxy.getAMWClientProvider() != null) {
               return this.agentProxy.getAMWClientProvider();
            }
         }
      }

      return this.antiMalwareClientProvider;
   }

   public ZohoMalwareConfiguration getZohoMalwareConfig() {
      this.getAntiMalwareClientProvider();
      if (this.avRemoteConfig != null) {
         return this.avRemoteConfig.getZohoMalwareConfiguration();
      } else {
         return this.avConfig == null ? null : this.avConfig.getZohoMalwareConfiguration();
      }
   }

   public AntivirusConfiguration getAvConfig() {
      this.getAntiMalwareClientProvider();
      return this.avRemoteConfig != null ? this.avRemoteConfig : this.avConfig;
   }

   public long getAccessInfoExpiryScheduleInterval() {
      return this.accessInfoExpiryScheduleInterval;
   }

   public long getLockInfoExpiryScheduleInterval() {
      return this.lockInfoExpiryScheduleInterval;
   }

   public boolean enableNewThrottle() {
      return this.enableNewThrottle;
   }

   public int getRedisCacheUpdateTimeFactor() {
      return this.redisCacheUpdateTimeFactor;
   }

   public int getRedisCacheUpdateCountFactor() {
      return this.redisCacheUpdateCountFactor;
   }

   public long getRedisCacheUpdateTimeInterval() {
      return this.redisCacheUpdateTimeInMillis;
   }

   public long getRedisCacheUpdateCountLimit() {
      return this.redisCacheUpdateCountLimit;
   }

   public int getInitialThresholdPercent() {
      return this.initialThresholdPercent;
   }

   public int getSecondaryThresholdPercent() {
      return this.secondaryThresholdPercent;
   }

   public void addZipSanitizerRule(ZipSanitizerRule zipRule) {
      if (!this.zipSanitizerRuleMap.containsKey(zipRule.getName())) {
         this.zipSanitizerRuleMap.put(zipRule.getName(), zipRule);
      } else {
         throw new RuntimeException(" <zip-extractor>  rule name=\"" + zipRule.getName() + "\" already defined");
      }
   }

   public ZipSanitizerRule getZipSanitizerRule(String zipSanitizerName) {
      if (this.zipSanitizerRuleMap.containsKey(zipSanitizerName)) {
         return this.zipSanitizerRuleMap.get(zipSanitizerName);
      } else {
         logger.log(Level.SEVERE, "zip-sanitizer rule for  name \"{0}\" is not configured ", zipSanitizerName);
         throw new IAMSecurityException("ZIPSANITIZER_RULE_NOT_CONFIGURED");
      }
   }

   protected void setPIIDetectorRule(Element classifier) {
      this.piiDetectorRule = new PIIDetectorRule(classifier);
   }

   public void initPiiDetector() {
      try {
         if (this.isEnabledSecretParamLoggingMask() && this.isEnabledPiiDetector()) {
            PIIDetectorFactory detectorFactory = PIIDetectorFactory.getFactoryInstance();
            piiDetector = detectorFactory.getDetector(
               Arrays.asList(DetectionType.REGEX, DetectionType.ZLABPII),
               this.piiDetectorRule.getCategoryList(),
               this.piiDetectorRule.getSensitivityList(),
               this.piiDetectorRule.getPiiHandler()
            );
            logger.log(Level.INFO, "PII Detector initialized");
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "PII Detetor initialization failed", (Throwable)var2);
      }
   }

   public static PIIDetector getPiiDetector() {
      return piiDetector;
   }

   public static void resetPiiDetector() {
      piiDetector = null;
   }

   public CookieRequestHeaderRule getInternalCookieRule() {
      return this.internalCookieRule;
   }

   public boolean isEnforcementMode() {
      return this.isEnforcementMode;
   }

   public boolean isLearningMode() {
      return this.isLearningMode;
   }

   protected void addCommonThrottlesRule(ThrottlesRule throttlesRule) {
      if (this.commonThrottlesRuleMap == null) {
         this.commonThrottlesRuleMap = new HashMap<>();
      }

      List<ThrottlesRule> throttlesList = this.commonThrottlesRuleMap.get(throttlesRule.getWindow());
      if (throttlesList == null) {
         this.commonThrottlesRuleMap.put(throttlesRule.getWindow(), throttlesList = new ArrayList<>());
      }

      this.addRequiredCachePoolNames(throttlesRule);
      throttlesList.add(throttlesRule);
   }

   public List<ThrottlesRule> getCommonThrottlesRuleList(ThrottlesRule.Windows throttlesWindow) {
      return this.commonThrottlesRuleMap != null ? this.commonThrottlesRuleMap.get(throttlesWindow) : null;
   }

   public Map<ThrottlesRule.Windows, List<ThrottlesRule>> getCommonThrottlesRuleMap() {
      return this.commonThrottlesRuleMap;
   }

   public static PatternMatcherWrapper.PatternMatcherMode getPatternMatcherMode() {
      return patternMatcherMode;
   }

   public String getCaptchaUrl() {
      return this.showCaptchaURL;
   }

   public List<SecurityFilterProperties.JSON_INVALID_VALUE_TYPE> getJsonInvalidValuesList() {
      return this.json_Invalid_Values_List;
   }

   public int getXSSFilterMaxLogSize() {
      return this.maxLogSize;
   }

   public SecurityFilterProperties.DispatcherValidationMode getReqDispValidationMode() {
      return this.reqDispValidationMode;
   }

   public Form getNormalizationForm() {
      return this.normalizationForm;
   }

   public boolean isNormalizationEnabled() {
      return this.isNormalizationEnabled;
   }

   public TempFileUploadDirMonitoring getTempFileUploadDirMonitoring() {
      return this.tempFileUploadDirMonitoring;
   }

   public DbCacheMetricsMonitoring getDbCacheMetricsMonitoring() {
      return this.dbCacheMetricsMonitoring;
   }

   public SecurityFilterProperties.FollowServletStdMode followServletStdForUrlPath() {
      return this.followServletStdForUrlPath;
   }

   public static boolean isROOTContext() {
      return "ROOT".equalsIgnoreCase(getContextName());
   }

   public void addExceptionRule(ExceptionRule rule) {
      this.exceptionRuleMap.put(rule.getExceptionName(), rule);
   }

   public ExceptionRule getExceptionRule(String exceptionName) {
      return this.exceptionRuleMap.get(exceptionName);
   }

   public PayloadEncryptionKeyManager getPayloadEncryptionKeyManager() {
      return this.payloadEncryptionKeyManager;
   }

   public void addEncryptionProtectionRule(EncryptionProtectionRule rule) {
      if (this.encryptionProtectionRuleMap == null) {
         this.encryptionProtectionRuleMap = new HashMap<>();
      } else if (this.encryptionProtectionRuleMap.containsKey(rule.getName())) {
         throw new RuntimeException("Encryption protection rule : " + rule.getName() + " is already defined");
      }

      this.encryptionProtectionRuleMap.put(rule.getName(), rule);
   }

   public EncryptionProtectionRule getEncryptionProtectionRule(String encryptionName) {
      return this.encryptionProtectionRuleMap != null ? this.encryptionProtectionRuleMap.get(encryptionName) : null;
   }

   public Collection<EncryptionProtectionRule> getEncryptionProtectionRules() {
      return this.encryptionProtectionRuleMap != null ? this.encryptionProtectionRuleMap.values() : null;
   }

   EncryptionProtectionRule getEncryptionProtectionRule(String algorithm, int size, String scope) {
      if (this.encryptionProtectionRuleMap != null) {
         for (EncryptionProtectionRule rule : this.encryptionProtectionRuleMap.values()) {
            if (rule.getScope().equalsIgnoreCase(scope)
               && (rule.getAlgorithm() == null && rule.getSize() == -1 || rule.getAlgorithm().equals(algorithm) && rule.getSize() == size)) {
               return rule;
            }
         }
      }

      return null;
   }

   private static String getPropertiesFromSecurityConfig(String propertyName, SecurityFilterProperties sfp) {
      return sfp.getProperties().containsKey(propertyName) ? sfp.getProperties().getProperty(propertyName) : null;
   }

   private Properties getProperties() {
      return this.properties;
   }

   public String getDeskDomain() {
      return this.deskDomain;
   }

   public boolean torIPBlockingEnabled() {
      return this.blockTorIPAccess;
   }

   public boolean isCORSCheckForBrowserExtensionReqDisabled() {
      return this.disableCORSCheckForBrowserExtensionReq;
   }

   public boolean fileUploadAfterAuthentication() {
      return this.fileUploadAfterAuthentication;
   }

   public static String getZohoSecurityServerHost() {
      return zohoSecurityServerHost;
   }

   public int getMaxLenForParamValInAppLog() {
      return this.maxLenForParamValInAppLog;
   }

   void setAgentProxy(WAFAgentProxy agentProxy) {
      this.agentProxy = agentProxy;
      this.setAMWClient();
      this.setHttpProxy();
      this.agentProxy.setProperties(this.properties);
   }

   private void setHttpProxy() {
      if (proxyEnabled && proxy != null && this.agentProxy != null) {
         this.agentProxy.setHttpProxy(proxy);
      }
   }

   private void setAMWClient() {
      try {
         if (this.agentProxy != null) {
            String avServerVal = this.agentProxy.getAVServer();
            if (avServerVal != null) {
               String[] avServer = avServerVal.split(":");
               if (avServer.length == 2) {
                  String host = avServer[0];
                  int port = Integer.parseInt(avServer[1]);
                  String icapConfig = null;
                  ZohoMalwareConfiguration remoteClamconfig = new ZohoMalwareConfiguration(host, port);
                  if (this.avConfig != null) {
                     ZohoMalwareConfiguration localClamconfig = this.avConfig.getZohoMalwareConfiguration();
                     if (localClamconfig != null) {
                        remoteClamconfig.setNonPersistenScan(localClamconfig.isNonPersistentScan());
                        remoteClamconfig.setReadTimeOut(localClamconfig.getReadTimeOut());
                        remoteClamconfig.setConnectionTimeOut(localClamconfig.getConnectionTimeOut());
                        remoteClamconfig.setZohoMalwareInstrumentation(localClamconfig.isZohoMalwareInstrumentationEnabled());
                        remoteClamconfig.setPersistantConnections(localClamconfig.getPersistantConnections());
                     }

                     if (this.properties.containsKey("icap.av.config")) {
                        icapConfig = this.properties.getProperty("icap.av.config");
                        logger.log(Level.INFO, "ICAP Vendor AV configured");
                     }
                  }

                  this.avRemoteConfig = AntivirusConfiguration.init(remoteClamconfig, icapConfig);
                  this.agentProxy.setAMWClient(this.avRemoteConfig.newAntiMalwareClientProvider());
                  logger.log(Level.SEVERE, "New AVConfig {0} : {1}", new Object[]{remoteClamconfig.getHost(), remoteClamconfig.getPort()});
               }
            }
         }
      } catch (IllegalAccessException | ClassNotFoundException | InstantiationException var8) {
         logger.log(Level.SEVERE, "Exception occurred while setting New AVConfig , Exception : {0}", new Object[]{var8.getMessage()});
      }
   }

   public WAFAgentProxy getAgentProxy() {
      return this.agentProxy;
   }

   public boolean isAgentProxyInitialized() {
      return this.agentProxy != null;
   }

   public boolean isSetCSRFCookieHttpOnly() {
      return this.setCSRFCookieHttpOnly;
   }

   public boolean isEnablePayloadEncryptionKeyTimeout() {
      return this.enablePayloadEncryptionKeyTimeout;
   }

   public int getPayloadEncryptionKeyTimeOutInMillis() {
      return this.payloadEncryptionKeyTimeOutInMillis;
   }

   public boolean isIgnoreURIPrefixForWafURLOnly() {
      return this.ignorePrefixForWafURLOnly;
   }

   public SecurityFilterProperties.WebhookURLValidationMode getWebhookURLValidationMode() {
      return this.webhookUrlValidationMode;
   }

   public void initJsonLibrary() {
      if (SecurityFilterProperties.JsonParserType.JACKSON == this.jsonParserType) {
         jsonLibrary = JacksonLibrary.INSTANCE;
         if (JacksonLibrary.initFailed) {
            throw new IAMSecurityException("JSON_PARSER_INITIALIZATION_ERROR");
         }

         try {
            JacksonLibrary.initReaderWithProperties(this.enabledJacksonReadFeatures);
         } catch (Exception var2) {
            logger.log(Level.SEVERE, "Exception occurred while setting JsonReadFeature , Exception : {0}", new Object[]{var2.getMessage()});
            throw new IAMSecurityException("JSON_PARSER_INITIALIZATION_ERROR");
         }
      } else {
         jsonLibrary = JsonOrgLibrary.INSTANCE;
      }

      logger.log(Level.INFO, "Using JSON library {0}.", jsonLibrary.getClass().getName());
   }

   public List<JsonReadFeature> getJacksonReadFeatures() {
      return this.enabledJacksonReadFeatures;
   }

   public static JSONLibrary getJsonLibrary() {
      return jsonLibrary;
   }

   public String getZohoSecurityPortalId() {
      return this.zohoSecurityPortalId;
   }

   public static enum CORS_REQUEST_TYPE {
      PREFLIGHT,
      APPLICATION;
   }

   public static enum DispatcherValidationMode {
      LEARNING,
      ENFORCEMENT;

      public static SecurityFilterProperties.DispatcherValidationMode propertyToEnum(String mode) {
         String var1 = StringUtil.toLowerCase(mode);
         switch (var1) {
            case "learning":
               return LEARNING;
            case "enforcement":
               return ENFORCEMENT;
            default:
               throw new RuntimeException("Invalid request dispatcher validation mode \"" + mode + "\"");
         }
      }
   }

   public static enum ErrorPageValidationMode {
      LOGGING("logging"),
      ENFORCEMENT("enforcement");

      private String mode = null;

      private ErrorPageValidationMode(String mode) {
         this.mode = mode;
      }

      public String getMode() {
         return this.mode;
      }
   }

   public static enum FollowServletStdMode {
      LOGGING,
      ENFORCEMENT,
      DISABLED;

      public static SecurityFilterProperties.FollowServletStdMode propertyToEnum(String mode) {
         String var1 = StringUtil.toLowerCase(mode);
         switch (var1) {
            case "true":
            case "logging":
               return LOGGING;
            case "enforcement":
               return ENFORCEMENT;
            case "false":
            case "disabled":
               return DISABLED;
            default:
               throw new RuntimeException("Invalid FollowServletStdn mode \"" + mode + "\"");
         }
      }
   }

   public static enum InputStreamValidationMode {
      LOG("log"),
      ERROR("error");

      private String validationMode = null;

      private InputStreamValidationMode(String mode) {
         this.validationMode = mode;
      }

      public String getMode() {
         return this.validationMode;
      }
   }

   public static enum JSON_INVALID_VALUE_TYPE {
      JSONNULL("jsonnull (null) "),
      EMPTYSTRING("emptystring (\" \") "),
      EMPTYOBJECT("emptyobject { } "),
      EMPTYARRAY("emptyarray [ ] ");

      private String value;

      private JSON_INVALID_VALUE_TYPE(String value) {
         this.value = value;
      }

      public String getValue() {
         return this.value;
      }
   }

   public static enum JsonParserType {
      JACKSON,
      ORGJSON;

      public static SecurityFilterProperties.JsonParserType propertyToEnum(String parserType) {
         String var1 = StringUtil.toLowerCase(parserType);
         switch (var1) {
            case "jackson":
               return JACKSON;
            case "orgjson":
               return ORGJSON;
            default:
               throw new RuntimeException("Invalid json parser \"" + parserType + "\"");
         }
      }
   }

   public static enum NormalizationForm {
      NFC(Form.NFC),
      NFKC(Form.NFKC),
      NFD(Form.NFD),
      NFKD(Form.NFKD);

      private Form form = null;

      private NormalizationForm(Form form) {
         this.form = form;
      }

      public Form getForm() {
         return this.form;
      }

      public static Form propertyToEnum(String form) {
         String var1 = StringUtil.toUpperCase(form);
         switch (var1) {
            case "NFC":
               return NFC.getForm();
            case "NFKC":
               return NFKC.getForm();
            case "NFD":
               return NFD.getForm();
            case "NFKD":
               return NFKD.getForm();
            default:
               throw new RuntimeException("Invalid string normalization form \"" + form + "\"");
         }
      }
   }

   public static enum RequestHeaderValidationMode {
      DISABLE("disable"),
      LOGGING("logging"),
      LEARNING("learning"),
      ENFORCEMENT("enforcement");

      private String mode = null;

      private RequestHeaderValidationMode(String mode) {
         this.mode = mode;
      }

      public String getMode() {
         return this.mode;
      }
   }

   public static enum WebhookURLValidationMode {
      FILTER,
      ERROR;

      public static SecurityFilterProperties.WebhookURLValidationMode propertyToEnum(String mode) {
         String var1 = StringUtil.toLowerCase(mode);
         switch (var1) {
            case "filter":
               return FILTER;
            case "error":
               return ERROR;
            default:
               throw new RuntimeException("Invalid webhook url validation mode \"" + mode + "\"");
         }
      }
   }
}
