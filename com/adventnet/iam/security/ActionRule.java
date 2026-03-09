package com.adventnet.iam.security;

import com.zoho.security.ProxyInfo;
import com.zoho.security.apiimpact.APIImpact;
import com.zoho.security.eventfw.ExecutionTimer;
import com.zoho.security.eventfw.pojos.log.ZSEC_PERFORMANCE_ANOMALY;
import com.zoho.waf.api.http.WAFAppHttpAPI;
import com.zoho.waf.util.StringUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

public class ActionRule extends WAFAppHttpAPI {
   private static final Logger logger = Logger.getLogger(ActionRule.class.getName());
   private String path = null;
   private String regexSubstitutedPath = null;
   private String prefix = null;
   private String requestMethod = null;
   private String operationParam = null;
   private String operationValue = null;
   private String uniquePath = null;
   private boolean isCSRFProtected = false;
   private boolean disableGetApiCsrf = false;
   private boolean setCSRFCookie = true;
   private boolean disableCSRFCookieAdditionForUnauthURL = false;
   private boolean internal = false;
   private boolean trusted = false;
   private boolean isAPI = false;
   private boolean isISC = false;
   private String iscScope = null;
   private String apiScope = null;
   private List<String> scopedServices = null;
   private String runAsGroupIdParam = null;
   private String runAsGroupTypeParam = null;
   private String[] roles = null;
   private String[] appAccountMemberRoles = null;
   private boolean dynamicParams = false;
   private String authentication = null;
   private boolean disableDosControl = false;
   private Object accountsAttributes = null;
   private boolean throwAllErrors = false;
   private boolean urlXSSValidation = true;
   private boolean doscookie = false;
   private String operationType = null;
   private long maxFileSize = -1L;
   private Map<String, ParameterRule> paramRuleMap = new LinkedHashMap<>();
   private Map<String, ParameterRule> paramNameRegexRuleMap = new LinkedHashMap<>();
   private Map<String, ParameterRule> allParamRules = null;
   private Map<String, UploadFileRule> allFileRuleMap = new LinkedHashMap<>();
   private Map<String, UploadFileRule> fileRuleMap = new LinkedHashMap<>();
   private Map<String, UploadFileRule> fileRegexRuleMap = new LinkedHashMap<>();
   private HashMap<String, String> customAttributes = null;
   private boolean containsImportContent = false;
   private long maxRequestSizeInKB = -1L;
   private long fileUploadMaxSize = -1L;
   private int maxPartHeaderSize = -1;
   private boolean loginThrowError = false;
   private SecurityFilterProperties filterProps = null;
   private List<String> secretParamNames = new ArrayList<>();
   private List<ParameterRule> secretParamNameRegexRules = new ArrayList<>();
   private List<String> secretRequestHeaders = new ArrayList<>();
   private Map<String, ParameterRule> partialMaskingParamRuleMap;
   private Map<String, ParameterRule> partialMaskingReqHeaderRuleMap;
   private String jsonImpurity = null;
   private List<OrCriteriaRule> orCriteriaRules;
   private List<String> paramGroupList = new ArrayList<>();
   public boolean hasJSONSecretParam = false;
   private boolean internalOrTrusted = false;
   private String urlType = null;
   private boolean isPatternURL = false;
   private ParameterRule extraParameterRule = null;
   private boolean isDisableExtraparam = false;
   private List<String> oAuthScopeList = null;
   private List<String> orgOAuthScopeList = null;
   private List<String> authTypeList = null;
   private Map<String, ResponseHeaderRule> responseHeaderMap = new HashMap<>();
   private Map<String, HeaderRule> requestHeaderMapWithStrictName = new HashMap<>();
   private List<String> mandatoryRequestHeaders = new ArrayList<>();
   private Map<String, HeaderRule> requestHeaderMapWithRegexName = new HashMap<>();
   private CookieRequestHeaderRule cookieRule;
   private UserAgentRequestHeaderRule userAgentRule;
   private List<String> disableSafeHeaders = new ArrayList<>();
   private List<String> disableHeaders = new ArrayList<>();
   private List<String> disableCacheHeaders = null;
   static final String REQUESTTAG = "request";
   static final String HEADERSTAG = "headers";
   static final String HEADERTAG = "header";
   static final String NAMEATTRIBUTE = "name";
   private ResponseRule responseRule = null;
   private String systemAuth = "required";
   private List<String> allowedServicesViaProxy;
   private boolean blockProxyRequest = false;
   private boolean isURLRestrictedViaImport = false;
   private Boolean ignoreExtraParam = null;
   protected Map<ThrottlesRule.Windows, List<ThrottlesRule>> throttlesRuleMap = null;
   private boolean dynamicThrottles = false;
   private int throttleCreditScore;
   protected boolean skipHipDigestParamFromExtraParamValidation = false;
   private boolean captchaVerification;
   boolean hasOldThrottleConfiguration;
   boolean dbCacheForServiceScopeThrottles;
   private static final int OLD_SINGLE_THROTTLES_RULE_INDEX = 0;
   private List<String> webhookAccessMethods = null;
   private boolean isWebhookSupported = false;
   private boolean isWebhookURL = false;
   private static final List<String> WEBHOOK_SUPPORTED_METHODS = Arrays.asList("GET", "HEAD");
   private boolean dcSystemAuth = false;
   private boolean isErrorPage = false;
   private String module = null;
   private String sub_module = null;
   private String operation = null;
   private boolean parseRequestBody = true;
   private boolean parseMultipartOffline = false;
   private boolean dynamicParseRequestBody = false;
   private ActionRule.CORSConfigType corsConfigType = ActionRule.CORSConfigType.NONE;
   private boolean isPartsConfiguredForMultipart = false;
   private boolean isRequestBodyRequiredForVerification = false;
   private Pattern requestDispatchURIsPattern;
   private boolean skipROCheck = false;
   private String tempFileNamePathAttribute;
   private List<BlacklistRule> blacklistedUrlRules;
   private boolean blockTorIPAccess = false;
   private boolean skipInputstreamValidation = false;
   private String allowAccessFor = null;
   private String description = null;
   private WAFAppHttpAPI appHttpAPI;
   private boolean dynamicURLRedirect = false;
   private boolean fileUploadAfterAuthentication = false;
   private String encryptionProtectionRuleName;
   private ActionRule.ImpactType impactType;
   private APIImpact apiImpact;
   private boolean enableRequestPartialPayloadEncryption = false;
   private Boolean enableResponsePayloadEncryption = null;

   public ActionRule() {
   }

   public ActionRule(SecurityFilterProperties filterProperties, Element element) {
      this.filterProps = filterProperties;
      this.customAttributes = SecurityUtil.convertToMap(element);
      this.setPath(getURLAttribute(element, "path"));
      this.setMethod(getURLAttribute(element, "method"));
      this.description = getURLAttribute(element, "description");
      this.setOperationParam(getURLAttribute(element, "operation-param"));
      this.setOperationValue(getURLAttribute(element, "operation-value"));
      this.setCSRFProtected("true".equalsIgnoreCase(getURLAttribute(element, "csrf")));
      this.disableGetApiCsrf = "true".equalsIgnoreCase(element.getAttribute("disable-get-api-csrf"));
      this.setCSRFCookie = !"false".equalsIgnoreCase(getURLAttribute(element, "set-csrf-cookie"));
      this.internal = "true".equalsIgnoreCase(getURLAttribute(element, "internal"));
      this.trusted = "true".equalsIgnoreCase(getURLAttribute(element, "trusted"));
      this.throwAllErrors = "true".equalsIgnoreCase(getURLAttribute(element, "throwallerrors"));
      this.apiScope = getURLAttribute(element, "apiscope");
      String oAuthScopeStr = getURLAttribute(element, "oauthscope");
      if (SecurityUtil.isValid(oAuthScopeStr)) {
         this.setOAuthScopeList(oAuthScopeStr);
      }

      String orgOAuthScopeStr = getURLAttribute(element, "org-oauthscope");
      if (SecurityUtil.isValid(orgOAuthScopeStr)) {
         this.setOrgOAuthScopeList(orgOAuthScopeStr);
      }

      String authType = getURLAttribute(element, "auth-type");
      if (SecurityUtil.isValid(authType)) {
         this.setAuthTypeList(authType);
      }

      this.isAPI = SecurityUtil.isValid(this.apiScope)
         || SecurityUtil.isValid(oAuthScopeStr)
         || SecurityUtil.isValid(orgOAuthScopeStr)
         || "true".equalsIgnoreCase(getURLAttribute(element, "api"));
      this.iscScope = getURLAttribute(element, "iscscope");
      this.isISC = SecurityUtil.isValid(this.iscScope) || "true".equalsIgnoreCase(getURLAttribute(element, "isc"));
      this.runAsGroupIdParam = getURLAttribute(element, "runas-groupid-param");
      this.runAsGroupTypeParam = getURLAttribute(element, "runas-grouptype-param");
      this.urlXSSValidation = !"false".equalsIgnoreCase(getURLAttribute(element, "xss"));
      this.loginThrowError = "true".equalsIgnoreCase(getURLAttribute(element, "login-throwerror"));
      this.doscookie = "true".equalsIgnoreCase(getURLAttribute(element, "dos-cookie"));
      this.urlType = getURLAttribute(element, "url-type");
      this.isPatternURL = "true".equals(getURLAttribute(element, "path-regex"));
      if (!this.isPatternURL) {
         this.isPatternURL = "dynamic".equals(this.urlType)
            || "multiple".equals(this.urlType)
            || this.path.indexOf("*") > -1
            || this.path.indexOf("[") > -1
            || this.path.indexOf("(") > -1;
      }

      String maxRequestSizeStr = getURLAttribute(element, "max-request-size");
      if (SecurityUtil.isValid(maxRequestSizeStr)) {
         this.maxRequestSizeInKB = Long.parseLong(maxRequestSizeStr);
      }

      String fileUploadMaxSizeStr = getURLAttribute(element, "file-upload-max-size");
      if (SecurityUtil.isValid(fileUploadMaxSizeStr)) {
         try {
            this.setFileUploadMaxSize(Long.parseLong(fileUploadMaxSizeStr));
         } catch (IAMSecurityException var22) {
            logger.log(Level.SEVERE, "The ''file-upload-max-size'' value is must be greater than -1. Path: \"{0}\"", new Object[]{this.path});
            throw var22;
         }
      }

      String partHeaderSizeLimit = element.getAttribute("max-part-header-size");
      if (SecurityUtil.isValid(partHeaderSizeLimit)) {
         int maxPartHeaderSize = Integer.parseInt(partHeaderSizeLimit);
         if (maxPartHeaderSize <= 0) {
            logger.log(Level.SEVERE, "The \"max-part-header-size\" value must be greater than 0. Path: \"{0}\"", new Object[]{this.path});
            throw new IAMSecurityException("INVALID_CONFIGURATION");
         }

         this.setMaxPartHeaderSize(maxPartHeaderSize);
      }

      this.operationType = getURLAttribute(element, "operation-type");
      this.authentication = getURLAttribute(element, "authentication");
      this.disableDosControl = "true".equalsIgnoreCase(getURLAttribute(element, "disable-dos-control"));
      String rolesStr = getURLAttribute(element, "roles");
      if (SecurityUtil.isValid(rolesStr)) {
         this.setRoles(rolesStr.split(","));
      }

      String appAccountMemberRolesStr = getURLAttribute(element, "app-account-member-roles");
      if (SecurityUtil.isValid(appAccountMemberRolesStr)) {
         this.setAppAccountMemberRoles(appAccountMemberRolesStr.split(","));
      }

      this.dynamicParams = "true".equalsIgnoreCase(getURLAttribute(element, "dynamic-params"));
      String scopedServicesStr = getURLAttribute(element, "scoped-services");
      if (SecurityUtil.isValid(scopedServicesStr)) {
         this.scopedServices = SecurityUtil.getStringAsList(scopedServicesStr, ",");
      }

      this.jsonImpurity = getURLAttribute(element, "response-json-impurity");
      this.internalOrTrusted = "true".equalsIgnoreCase(getURLAttribute(element, "internalortrusted"));
      this.isWebhookURL = "true".equalsIgnoreCase(getURLAttribute(element, "webhook-url"));
      String webhookMethods = getURLAttribute(element, "webhook-access-method");
      if (SecurityUtil.isValid(webhookMethods)) {
         this.webhookAccessMethods = new ArrayList<>();

         for (String wmethod : StringUtil.toUpperCase(webhookMethods).split(",")) {
            if (!WEBHOOK_SUPPORTED_METHODS.contains(wmethod)) {
               throw new RuntimeException("\"" + wmethod + "\" not supported in the webhook-access-method attribute in the url " + this.getPath() + "'\n");
            }

            this.webhookAccessMethods.add(wmethod);
         }

         this.isWebhookSupported = true;
      }

      String sAuth = getURLAttribute(element, "system-auth");
      if (SecurityUtil.isValid(sAuth)) {
         this.systemAuth = StringUtil.toLowerCase(sAuth);
      }

      this.blockProxyRequest = this.isInternal() || SecurityUtil.isValidList(this.scopedServices) && !this.systemAuth.equals("optional");
      this.isURLRestrictedViaImport = this.internal || this.internalOrTrusted;
      this.isDisableExtraparam = "true".equalsIgnoreCase(getURLAttribute(element, "disable-extraparam"));
      String ignoreExtraParam = getURLAttribute(element, "ignore-extraparam");
      if (SecurityUtil.isValid(ignoreExtraParam)) {
         this.setIgnoreExtraParam("true".equalsIgnoreCase(ignoreExtraParam));
      }

      if (this.isDisableExtraparam && "true".equalsIgnoreCase(ignoreExtraParam)) {
         throw new RuntimeException(
            "Invalid extraparam configuration :: Either disable-extraparam or ignore-extraparam attribute should be used for the URL '"
               + this.getPath()
               + "'\n"
         );
      } else {
         this.captchaVerification = "true".equals(getURLAttribute(element, "captcha-verification"));
         this.dcSystemAuth = "true".equalsIgnoreCase(getURLAttribute(element, "dc-system-auth"));
         if (!this.dcSystemAuth || !this.internal && !this.internalOrTrusted && !SecurityUtil.isValid(this.scopedServices)) {
            if ("optional".equals(this.systemAuth)) {
               if (!this.isAuthenticationRequired()) {
                  throw new RuntimeException("system-auth='optional' not allowed for authentication public/optional URL '" + this.getPath() + "'\n");
               }

               if (!SecurityUtil.isValidList(this.scopedServices) && !this.dcSystemAuth) {
                  throw new RuntimeException("System authentication is missing for system-auth='optional' configured URL '" + this.getPath() + "'\n");
               }
            }

            this.isErrorPage = "true".equalsIgnoreCase(getURLAttribute(element, "error-page"));
            this.module = getURLAttribute(element, "zs-module");
            this.sub_module = getURLAttribute(element, "zs-sub-module");
            this.operation = getURLAttribute(element, "zs-operation");
            this.parseRequestBody = !"false".equalsIgnoreCase(getURLAttribute(element, "parse-request-body"));
            this.parseMultipartOffline = "true".equalsIgnoreCase(getURLAttribute(element, "parse-multipart-offline"));
            if (!this.parseRequestBody && this.parseMultipartOffline) {
               throw new RuntimeException(
                  "Invalid configuration :: Should not configure parseMultipartOffline when parseRequestBody is false for the same URL '"
                     + this.getPath()
                     + "'\n"
               );
            } else {
               this.dynamicParseRequestBody = "true".equalsIgnoreCase(getURLAttribute(element, "dynamic-parse-request-body"));
               this.isRequestBodyRequiredForVerification = "true".equalsIgnoreCase(getURLAttribute(element, "requestbody-required-for-verification"));
               this.skipROCheck = "true".equalsIgnoreCase(getURLAttribute(element, "skip-ro-check"));
               this.disableCSRFCookieAdditionForUnauthURL = "true".equalsIgnoreCase(getURLAttribute(element, "disable-csrf-cookie-addition-for-unauth-url"));
               if (this.disableCSRFCookieAdditionForUnauthURL && this.isAuthenticationRequired()) {
                  throw new RuntimeException(
                     "Invalid configuration :: CSRF cookie addition should not be disabled for authentication required URL '" + this.getPath() + "'\n"
                  );
               } else {
                  String encryptProtectionRuleName = element.getAttribute("encryption-protection");
                  if (SecurityUtil.isValid(encryptProtectionRuleName)) {
                     this.encryptionProtectionRuleName = encryptProtectionRuleName;
                  }

                  String reqPartialPayloadEncryption = getURLAttribute(element, "request-partial-payload-encryption");
                  if (SecurityUtil.isValid(reqPartialPayloadEncryption)) {
                     this.enableRequestPartialPayloadEncryption = "true".equalsIgnoreCase(reqPartialPayloadEncryption);
                  }

                  String enableResponseEncryption = getURLAttribute(element, "response-payload-encryption");
                  if (SecurityUtil.isValid(enableResponseEncryption)) {
                     this.enableResponsePayloadEncryption = "true".equalsIgnoreCase(enableResponseEncryption);
                  }

                  this.initBlacklistRule(element);
                  this.initParameterRuleMap(element);
                  this.initInputStreamRuleMap(element);
                  this.initParamOrStreamRule(element);
                  this.initUploadFileRuleMap(element);
                  this.initExtraParamRule(element);
                  if (this.extraParameterRule == null || !this.isDisableExtraparam && !"true".equalsIgnoreCase(ignoreExtraParam)) {
                     this.initResponseHeaderRule(element);
                     this.initRequestHeaderRule(element);
                     this.initResponseRule(element);
                     this.initThrottlesRule(element);
                     this.initProxyPolicies(element);

                     for (UploadFileRule rule : this.getUploadFileRuleList()) {
                        long size = rule.getMaxSizeInKB() * 1028L;
                        if (this.maxFileSize < size) {
                           this.maxFileSize = size;
                        }

                        if (rule.isImportURL()) {
                           this.containsImportContent = true;
                        }
                     }

                     if (this.fileUploadMaxSize != -1L) {
                        this.maxFileSize = this.fileUploadMaxSize;
                     }

                     this.isPartsConfiguredForMultipart = "true".equalsIgnoreCase(getURLAttribute(element, "parts-configured-for-mutlipart"));
                     this.setRequestDispatchURIs(getURLAttribute(element, "request-dispatch-uri-pattern"));
                     this.allowAccessFor = getURLAttribute(element, "allow-access-for");
                     this.dynamicURLRedirect = "true".equalsIgnoreCase(element.getAttribute("dynamic-redirect"));
                     this.skipInputstreamValidation = "true".equalsIgnoreCase(element.getAttribute("skip-inputstream-validation"));
                     if (this.skipInputstreamValidation && this.hasInputStream()) {
                        throw new RuntimeException(
                           "Invalid configuration :: Either <inputstream ../> tag or 'skip-inputstream-validation' attribute at <url> level should be specified for the URL '"
                              + this.getPath()
                              + "'\n"
                        );
                     } else {
                        String fileUploadAfterAuthStr = getURLAttribute(element, "fileupload-after-authentication");
                        if (SecurityUtil.isValid(fileUploadAfterAuthStr)) {
                           this.fileUploadAfterAuthentication = "true".equalsIgnoreCase(fileUploadAfterAuthStr);
                           if (!this.fileUploadAfterAuthentication && this.filterProps.fileUploadAfterAuthentication()) {
                              throw new RuntimeException(
                                 "Invalid configuration :: <url> : fileupload-after-authentication cannot be specified when <property> :enable.fileupload.after.authentication is true '"
                                    + this.getPath()
                                    + "'\n"
                              );
                           }
                        }

                        String impactType = getURLAttribute(element, "impact-type");
                        if (SecurityUtil.isValid(impactType)) {
                           this.impactType = ActionRule.ImpactType.valueOf(StringUtil.toUpperCase(impactType));
                           if (this.impactType == ActionRule.ImpactType.STATIC) {
                              this.apiImpact = new APIImpact();
                              String impactLevel = getURLAttribute(element, "impact-level");
                              if (SecurityUtil.isValid(impactLevel)) {
                                 this.apiImpact.setImpactLevel(Integer.parseInt(impactLevel));
                              }

                              String impactScope = getURLAttribute(element, "impact-scope");
                              if (SecurityUtil.isValid(impactScope)) {
                                 this.apiImpact.setImpactScope(APIImpact.ImpactScope.valueOf(StringUtil.toUpperCase(impactScope)));
                              }
                           }
                        }

                        super.path = this.path;
                        super.method = this.requestMethod;
                        String operationParamName = this.operationParam;
                        String operationParamValue = this.operationValue;
                        if ((operationParamName != null || operationParamValue != null) && (operationParamName == null || operationParamValue != null)) {
                           if (operationParamName == null) {
                              operationParamName = "__Z_WAF_ACTION_PARAM__";
                              this.name = this.name + "?operationValue=" + operationParamValue;
                           } else {
                              this.name = this.name + "?" + operationParamName + "=" + operationParamValue;
                           }
                        } else {
                           operationParamName = "__Z_WAF_ACTION_PARAM__";
                           operationParamValue = "__Z_WAF_ACTION_PARAM__";
                        }

                        super.actionParamName = operationParamName;
                        super.actionParamValue = operationParamValue;
                     }
                  } else {
                     throw new RuntimeException(
                        "Invalid extraparam configuration :: Either extraparameter rule or disable/ignore-extraparam should be specified for the URL '"
                           + this.getPath()
                           + "'\n"
                     );
                  }
               }
            }
         } else {
            throw new RuntimeException("dc-system-auth=\"true\" not allowed for internal/scoped-services configured URL'" + this.getPath() + "'\n");
         }
      }
   }

   public boolean isRequestPartialPayloadEncryptionEnabled() {
      return this.enableRequestPartialPayloadEncryption;
   }

   public boolean isResponsePayloadEncryptionEnabled() {
      return this.enableResponsePayloadEncryption == null
         ? this.filterProps.isResponsePayloadEncryptionEnabled() || this.filterProps.isFullPayloadEncryptionEnabled()
         : this.enableResponsePayloadEncryption;
   }

   public ActionRule.ImpactType getImpactType() {
      return this.impactType;
   }

   public APIImpact getAPIImpact() {
      return this.apiImpact;
   }

   public boolean skipROCheck() {
      return this.skipROCheck;
   }

   public boolean isRequestBodyRequiredForVerification() {
      return this.isRequestBodyRequiredForVerification;
   }

   void setRequestDispatchURIs(String urlAttribute) {
      if (SecurityUtil.isValid(urlAttribute)) {
         this.requestDispatchURIsPattern = Pattern.compile(urlAttribute);
      }
   }

   public Pattern getRequestDispatchURIsPattern() {
      return this.requestDispatchURIsPattern;
   }

   private void setAuthTypeList(String authTypeStr) {
      this.authTypeList = SecurityUtil.getStringAsList(authTypeStr, ",");
   }

   public boolean parseRequestBody() {
      return this.parseRequestBody;
   }

   public boolean parseMultipartOffline() {
      return this.parseMultipartOffline;
   }

   public boolean dynamicParseRequestBody() {
      return this.dynamicParseRequestBody;
   }

   public boolean isDCSystemAuthRequired() {
      return this.dcSystemAuth;
   }

   public boolean isISCSystemAuthRequired() {
      return SecurityUtil.isValidList(this.scopedServices);
   }

   public boolean isIgnoreExtraParam() {
      return this.ignoreExtraParam == null ? this.filterProps.isIgnoreExtraParam() : this.ignoreExtraParam;
   }

   private void setIgnoreExtraParam(boolean ignoreExtraParam) {
      this.ignoreExtraParam = ignoreExtraParam;
   }

   static String getURLAttribute(Element element, String attributeName) {
      String attributeValue = element.getAttribute(attributeName);
      if (!SecurityUtil.isValid(attributeValue) && !"urls".equals(element.getNodeName())) {
         attributeValue = ((Element)element.getParentNode()).getAttribute(attributeName);
         return SecurityUtil.isValid(attributeValue) ? attributeValue : null;
      } else {
         return attributeValue;
      }
   }

   public boolean hasInputStream() {
      return this.paramRuleMap.containsKey("zoho-inputstream");
   }

   public ParameterRule getInputStreamRule() {
      return this.paramRuleMap.get("zoho-inputstream");
   }

   public ParameterRule getParamOrStreamRule() {
      return this.paramRuleMap.get("zoho-paramorstream");
   }

   public boolean isDosCookieRequired() {
      return this.doscookie;
   }

   public List<String> getSecretParameters() {
      return this.secretParamNames;
   }

   public List<ParameterRule> getSecretParamNameRegexRules() {
      return this.secretParamNameRegexRules;
   }

   public Map<String, ParameterRule> getPartialMaskingParamRules() {
      return this.partialMaskingParamRuleMap;
   }

   public ParameterRule getPartialMaskingParamRule(String paramName) {
      return this.partialMaskingParamRuleMap != null ? this.partialMaskingParamRuleMap.get(paramName) : null;
   }

   public ParameterRule getPartialMaskingRequestHeaderRule(String headerName) {
      return this.partialMaskingReqHeaderRuleMap != null ? this.partialMaskingReqHeaderRuleMap.get(headerName) : null;
   }

   public Map<String, ParameterRule> getPartialMaskingRequestHeaderRules() {
      return this.partialMaskingReqHeaderRuleMap;
   }

   public List<String> getSecretRequestHeaders() {
      return this.secretRequestHeaders;
   }

   String getJSONImpurity() {
      return this.jsonImpurity;
   }

   public long getMaxFileSize() {
      return this.maxFileSize;
   }

   public boolean loginThrowError() {
      return this.loginThrowError;
   }

   public void setLoginThrowError(boolean value) {
      this.loginThrowError = value;
   }

   public boolean throwAllErrors() {
      return this.throwAllErrors;
   }

   public void setThrowAllErrors(boolean throwAllErrors) {
      this.throwAllErrors = throwAllErrors;
   }

   public boolean getURLXSSValidation() {
      return this.urlXSSValidation;
   }

   public void setURLXSSValidation(boolean urlXSSValidation) {
      this.urlXSSValidation = urlXSSValidation;
   }

   public String getPath() {
      return this.path;
   }

   public void setPath(String path) {
      this.path = path;
   }

   public String getRegexSubstitutedPath() {
      return this.regexSubstitutedPath;
   }

   public void setRegexSubstitutedPath(String path) {
      this.regexSubstitutedPath = path;
   }

   public void setMethod(String method) {
      this.requestMethod = method;
   }

   public String getMethod() {
      return this.requestMethod;
   }

   public String getOperationParam() {
      return this.operationParam;
   }

   public void setOperationParam(String operationParam) {
      this.operationParam = operationParam;
   }

   public String getOperationValue() {
      return this.operationValue.equals("ZSEC_DEFAULT_OPERATION_VALUE") ? null : this.operationValue;
   }

   public String getAuthentication() {
      return this.authentication;
   }

   public boolean isPublicURL() {
      return this.authentication == null || "".equals(this.authentication) || "public".equalsIgnoreCase(this.authentication);
   }

   public boolean isOptionalURL() {
      return "optional".equalsIgnoreCase(this.authentication);
   }

   public boolean isAuthenticationRequired() {
      return "required".equals(this.authentication);
   }

   public boolean isDoSControlDisabled() {
      return this.disableDosControl;
   }

   public boolean isInternal() {
      return this.internal;
   }

   public String getSystemAuth() {
      return this.systemAuth;
   }

   public boolean isSystemAuth() {
      return "optional".equals(this.systemAuth) && (this.isISCSystemAuthRequired() || this.isDCSystemAuthRequired());
   }

   boolean isSystemAuthRequired() {
      return "required".equals(this.systemAuth);
   }

   public boolean isSystemAuthOptional() {
      return "optional".equals(this.systemAuth);
   }

   public boolean isTrusted() {
      return this.trusted;
   }

   public void setScopedServices(List<String> scopedServices) {
      this.scopedServices = scopedServices;
   }

   public List<String> getScopedServices() {
      return this.scopedServices;
   }

   public Object getAccountsAttribute() {
      return this.accountsAttributes;
   }

   public ActionRule setAccountsAttribute(Object acctAttributes) {
      this.accountsAttributes = acctAttributes;
      return this;
   }

   public void setOperationValue(String operationValue) {
      this.operationValue = operationValue;
   }

   public boolean isPutURL() {
      return "put".equalsIgnoreCase(this.requestMethod);
   }

   public boolean isPatchURL() {
      return "patch".equalsIgnoreCase(this.requestMethod);
   }

   public boolean isCSRFProtected() {
      return this.isCSRFProtected;
   }

   public void setCSRFProtected(boolean isCSRFProtected) {
      this.isCSRFProtected = isCSRFProtected;
   }

   public void setCSRFCookie(boolean set) {
      this.setCSRFCookie = set;
   }

   public boolean isSetCSRFCookie() {
      return this.setCSRFCookie;
   }

   public boolean isDisabledCSRFCookieAdditionForUnauthURL() {
      return this.disableCSRFCookieAdditionForUnauthURL;
   }

   public boolean isCSRFCheckDisabledForGetApi() {
      return this.disableGetApiCsrf;
   }

   public boolean isErrorPage() {
      return this.isErrorPage;
   }

   public String[] getRoles() {
      return this.roles;
   }

   public void setRoles(String[] roles) {
      this.roles = roles;
   }

   public String[] getAppAccountMemberRoles() {
      return this.appAccountMemberRoles;
   }

   public void setAppAccountMemberRoles(String[] roles) {
      this.appAccountMemberRoles = roles;
   }

   public boolean isAPI() {
      return this.isAPI;
   }

   public void setAPI(boolean api) {
      this.isAPI = api;
   }

   public boolean isISC() {
      return this.isISC;
   }

   public void setISC(boolean isc) {
      this.isISC = isc;
   }

   public String getISCScope() {
      return this.iscScope;
   }

   public String getAPIScope() {
      return this.apiScope;
   }

   public String getRunAsGroupIdParam() {
      return this.runAsGroupIdParam;
   }

   public String getRunAsGroupTypeParam() {
      return this.runAsGroupTypeParam;
   }

   public boolean isAuthorized(String _userRoles) {
      if (this.roles != null && this.roles.length != 0) {
         if (_userRoles != null && !"".equals(_userRoles)) {
            String[] userRoles = _userRoles.split(";");
            if (userRoles.length == 0) {
               return false;
            } else {
               for (String role : this.roles) {
                  for (String urole : userRoles) {
                     if (role.equals(urole)) {
                        return true;
                     }
                  }
               }

               return false;
            }
         } else {
            return false;
         }
      } else {
         return true;
      }
   }

   private void setOAuthScopeList(String oAuthScopeStr) {
      this.oAuthScopeList = SecurityUtil.getStringAsList(oAuthScopeStr, ",");
   }

   private void setOrgOAuthScopeList(String orgOAuthScopeStr) {
      this.orgOAuthScopeList = SecurityUtil.getStringAsList(orgOAuthScopeStr, ",");
   }

   public List<String> getOAuthScopeList() {
      return this.oAuthScopeList;
   }

   public List<String> getOrgOAuthScopeList() {
      return this.orgOAuthScopeList;
   }

   public String getAuthType() {
      return this.authTypeList != null ? this.authTypeList.get(0) : null;
   }

   public List<String> getAuthTypeList() {
      return this.authTypeList;
   }

   public void enableCaptchaVerification() {
      this.captchaVerification = true;
   }

   public void disableCaptchaVerification() {
      this.captchaVerification = false;
   }

   public boolean isCaptchaVerificationEnabled() {
      return this.captchaVerification;
   }

   public String getUniquePath() {
      if (this.uniquePath == null) {
         this.uniquePath = this.appendUniqueComponents(this.prefix == null ? this.path : this.prefix + this.path);
      }

      return this.uniquePath;
   }

   private String appendUniqueComponents(String uniquePath) {
      if (SecurityUtil.isValid(this.requestMethod)) {
         uniquePath = this.requestMethod + " : " + uniquePath;
      }

      if (SecurityUtil.isValid(this.operationParam) && SecurityUtil.isValid(this.operationValue)) {
         uniquePath = uniquePath + "?" + this.operationParam + "=" + this.operationValue;
      }

      return uniquePath;
   }

   public String getPrefix() {
      return this.prefix;
   }

   public void setPrefix(String prefix) {
      this.prefix = prefix;
   }

   public ParameterRule getParameterRule(String paramName) {
      ParameterRule rule = this.paramRuleMap.get(paramName);
      if (rule != null) {
         return rule;
      } else {
         for (ParameterRule pr : this.paramNameRegexRuleMap.values()) {
            if (SecurityUtil.matchPattern(paramName, pr.getParamName(), this.filterProps)) {
               return pr;
            }
         }

         return null;
      }
   }

   public Map<String, ParameterRule> getParameterRules() {
      if (this.allParamRules == null) {
         this.allParamRules = new LinkedHashMap<>(this.paramRuleMap);
         this.allParamRules.putAll(this.paramNameRegexRuleMap);
      }

      return this.allParamRules;
   }

   public Map<String, ParameterRule> getParamRuleMap() {
      return this.paramRuleMap;
   }

   public Map<String, ParameterRule> getParamNameRegexRuleMap() {
      return this.paramNameRegexRuleMap;
   }

   public List<OrCriteriaRule> getOrCriteriaRules() {
      return this.orCriteriaRules;
   }

   void addParameterRule(ParameterRule rule, boolean throwErrorIfExist) {
      Map<String, ParameterRule> parameterRuleMap = rule.isParamNameInRegex() ? this.paramNameRegexRuleMap : this.paramRuleMap;
      String paramName = rule.paramOrStreamConfig ? "zoho-paramorstream" : rule.getParamName();
      if (!parameterRuleMap.containsKey(paramName)) {
         parameterRuleMap.put(paramName, rule);
         this.addSecretParamRule(rule);
      } else if (throwErrorIfExist) {
         throw new RuntimeException("Parameter rule '" + rule.getParamName() + "' for the URL '" + this.getPath() + "' already defined ");
      }
   }

   private void addSecretParamRule(ParameterRule paramRule) {
      if (paramRule.isSecret()) {
         if (paramRule.isParamNameInRegex()) {
            this.secretParamNameRegexRules.add(paramRule);
         } else {
            this.secretParamNames.add(paramRule.getParamName());
         }
      } else if (paramRule.isMaskingRequiredPartially()) {
         this.partialMaskingParamRuleMap = (Map<String, ParameterRule>)(this.partialMaskingParamRuleMap == null
            ? new HashMap<>()
            : this.partialMaskingParamRuleMap);
         this.partialMaskingParamRuleMap.put(paramRule.getParamName(), paramRule);
      }
   }

   boolean containsImportContent() {
      return this.containsImportContent;
   }

   public long getMaxRequestSize() {
      return this.maxRequestSizeInKB;
   }

   public void setMaxRequestSize(long maxRequestSizeInKB) {
      this.maxRequestSizeInKB = maxRequestSizeInKB;
   }

   public int getMaxPartHeaderSize() {
      return this.maxPartHeaderSize;
   }

   public void setFileUploadMaxSize(long fileUploadMaxSizeInKB) {
      if (fileUploadMaxSizeInKB < 0L) {
         throw new IAMSecurityException("INVALID_CONFIGURATION");
      } else {
         this.fileUploadMaxSize = fileUploadMaxSizeInKB;
      }
   }

   private void setMaxPartHeaderSize(int maxPartHeaderSize) {
      this.maxPartHeaderSize = maxPartHeaderSize;
   }

   public boolean isFileUploadMaxSizeExceeded(long uploadedFilesSizeInKB) {
      return this.fileUploadMaxSize > -1L ? uploadedFilesSizeInKB > this.fileUploadMaxSize : false;
   }

   public long getFileUploadMaxSizeInKB() {
      return this.fileUploadMaxSize;
   }

   private void addUploadFileRule(UploadFileRule uploadFileRule) throws RuntimeException {
      Map<String, UploadFileRule> ruleMap = uploadFileRule.isNameRegex() ? this.fileRegexRuleMap : this.fileRuleMap;
      if (ruleMap.containsKey(uploadFileRule.getFieldName())) {
         throw new RuntimeException("File rule '" + uploadFileRule.getFieldName() + "' for the URL '" + this.getPath() + "' is already defined ");
      } else {
         ruleMap.put(uploadFileRule.getFieldName(), uploadFileRule);
         this.allFileRuleMap.put(uploadFileRule.getFieldName(), uploadFileRule);
      }
   }

   public UploadFileRule getUploadFileRule(String fieldName) {
      UploadFileRule fileRule = this.fileRuleMap.get(fieldName);
      if (fileRule == null) {
         for (UploadFileRule rule : this.fileRegexRuleMap.values()) {
            if (SecurityUtil.matchPattern(fieldName, rule.getFieldName(), this.filterProps)) {
               fileRule = rule;
               break;
            }
         }
      }

      return fileRule;
   }

   public Collection<UploadFileRule> getUploadFileRuleList() {
      return this.allFileRuleMap.values();
   }

   public void setCustomAttribute(String name, String value) {
      if (this.customAttributes == null) {
         this.customAttributes = new HashMap<>();
      }

      this.customAttributes.put(name, value);
   }

   public String getCustomAttribute(String name) {
      return this.customAttributes != null ? this.customAttributes.get(name) : null;
   }

   public List<String> getParamGroupList() {
      return this.paramGroupList;
   }

   public void setExtraParameterRule(ParameterRule rule) {
      this.extraParameterRule = rule;
   }

   public ParameterRule getExtraParameterRule() {
      return this.extraParameterRule;
   }

   public boolean isCORSUrl() {
      return this.corsConfigType != ActionRule.CORSConfigType.NONE || this.filterProps.corsConfigType != ActionRule.CORSConfigType.NONE;
   }

   public boolean isDisableExtraparam() {
      return this.isDisableExtraparam;
   }

   public void setDisableExtraparam(boolean isDisableExtraparam) {
      this.isDisableExtraparam = isDisableExtraparam;
   }

   public boolean isPatternURL() {
      return this.isPatternURL;
   }

   private void initThrottlesRule(Element urlEle) {
      this.dynamicThrottles = "true".equals(getURLAttribute(urlEle, "dynamic-throttles"));
      String throttleCreditScore = getURLAttribute(urlEle, "throttle-credit-score");
      if (SecurityUtil.isValid(throttleCreditScore)) {
         this.setThrottleCreditScore(Integer.valueOf(throttleCreditScore));
      }

      List<Element> throttlesElements = RuleSetParser.getChildNodesByTagName(urlEle, "throttles");
      if (!this.isDoSControlDisabled() || !this.dynamicThrottles && !SecurityUtil.isValidList(throttlesElements)) {
         if (this.hasOldThrottleConfiguration = this.hasOldThrottleConfiguration(urlEle)) {
            if (this.filterProps.isDisabledOldThrottleConfig()) {
               String errorMsg = "INVALID_THROTTLES_CONFIGURATION:: Error msg: \"Old throttle configuration is disabled. URL path: \""
                  + this.path
                  + "\", method: \""
                  + this.requestMethod
                  + "\", operation-param: \""
                  + this.operationParam
                  + "\", operation-value: \""
                  + this.operationValue
                  + "\", Reference: \"https://intranet.wiki.zoho.com/security/URL-Throttle.html#How_to_change_old_throttle_config_to_new_throttle_configuration\".";
               throw new RuntimeException(errorMsg);
            } else {
               this.initOldThrottleConfiguration(urlEle);
               if (isSkipHipDigestParamFromExtraParamValidation(this.throttlesRuleMap.get(ThrottlesRule.Windows.ROLLING).get(0))) {
                  this.skipHipDigestParamFromExtraParamValidation = true;
               }

               if (SecurityUtil.isValidList(throttlesElements)) {
                  String errorMsg = "INVALID_THROTTLES_CONFIGURATION:: Error msg: \"Same URL doesn't have both new and old throttle configuration. Team should migrate to the new throttles configuration\",  URL path: \""
                     + this.path
                     + "\", method: \""
                     + this.requestMethod
                     + "\", operation-param: \""
                     + this.operationParam
                     + "\", operation-value: \""
                     + this.operationValue
                     + "\", Reference: \"https://intranet.wiki.zoho.com/security/URL-Throttle.html#How_to_change_old_throttle_config_to_new_throttle_configuration\".";
                  throw new RuntimeException(errorMsg);
               }
            }
         } else {
            if (this.filterProps != null && this.filterProps.isDisabledServiceURLThrottles()) {
               boolean var13 = true;
            } else {
               boolean var10000 = false;
            }

            ThrottlesRule throttlesRule = null;

            for (Element throttlesEle : throttlesElements) {
               try {
                  if (this.filterProps != null && ThrottlesRule.Scopes.SERVICE.name().equals(throttlesEle.getAttribute("scope"))) {
                     if (this.filterProps.isDisabledServiceURLThrottles()) {
                        if (!this.filterProps.isConvertServiceUrlRollingThrottlesIntoAppserver()
                           || !ThrottlesRule.Windows.ROLLING.name().equals(throttlesEle.getAttribute("window"))) {
                           continue;
                        }

                        throttlesEle.setAttribute("scope", ThrottlesRule.Scopes.APPSERVER.name());
                     } else if (this.filterProps.isConvertServiceScopeThrottlesIntoAppserverScope()) {
                        throttlesEle.setAttribute("scope", ThrottlesRule.Scopes.APPSERVER.name());
                     }
                  }

                  throttlesRule = new ThrottlesRule(throttlesEle);
               } catch (RuntimeException var9) {
                  logger.log(
                     Level.SEVERE,
                     "ErrorMsg: \"{0}\", URL path: \"{1}\", method: \"{2}\", operation-param: \"{3}\", operation-value: \"{4}\".",
                     new Object[]{var9.getMessage(), this.path, this.requestMethod, this.operationParam, this.operationValue}
                  );
                  throw var9;
               }

               if (throttlesRule.getWindow() == ThrottlesRule.Windows.ROLLING
                  && !this.skipHipDigestParamFromExtraParamValidation
                  && isSkipHipDigestParamFromExtraParamValidation(throttlesRule)) {
                  this.skipHipDigestParamFromExtraParamValidation = true;
               }

               if (this.filterProps != null) {
                  this.filterProps.addRequiredCachePoolNames(throttlesRule);
               }

               this.addThrottlesRule(throttlesRule);
            }
         }
      } else {
         String errorMsg = "INVALID_THROTTLES_CONFIGURATION:: Error msg: \"throttles not supported for URL/URLs configuration with disable-dos-control=\"true\"";
         throw new RuntimeException(errorMsg);
      }
   }

   private boolean hasOldThrottleConfiguration(Element urlEle) {
      return SecurityUtil.isValid(getURLAttribute(urlEle, "duration")) || RuleSetParser.getChildNodesByTagName(urlEle, "throttle").size() > 0;
   }

   private void initOldThrottleConfiguration(Element urlEle) {
      ThrottlesRule throttlesRule = new ThrottlesRule(
         ThrottlesRule.Windows.ROLLING,
         ThrottlesRule.Scopes.APPSERVER,
         "true".equals(getURLAttribute(urlEle, "user")) ? "url.path+user.zuid" : "url.path+user.remoteip"
      );
      ThrottleRule throttle = null;

      try {
         if (SecurityUtil.isValid(getURLAttribute(urlEle, "duration"))) {
            ThrottleRule var8 = new RollingWindowThrottleRule(
               getURLAttribute(urlEle, "duration"),
               getURLAttribute(urlEle, "threshold"),
               getURLAttribute(urlEle, "lock-period"),
               "true".equals(getURLAttribute(urlEle, "hip")),
               getURLAttribute(urlEle, "watch-time"),
               getURLAttribute(urlEle, "violation-limit"),
               getURLAttribute(urlEle, "lock-factor")
            );
            throttlesRule.addThrottle(var8);
         }

         for (Element throttleEle : RuleSetParser.getChildNodesByTagName(urlEle, "throttle")) {
            throttle = ThrottleRule.createThrottleRule(throttleEle, ThrottlesRule.Windows.ROLLING);
            throttlesRule.addThrottle(throttle);
         }

         this.addThrottlesRule(throttlesRule);
      } catch (RuntimeException var7) {
         logger.log(
            Level.SEVERE,
            "ErrorMsg: \"{0}\", URL path: \"{1}\", method: \"{2}\", operation-param: \"{3}\", operation-value: \"{4}\".",
            new Object[]{var7.getMessage(), this.path, this.requestMethod, this.operationParam, this.operationValue}
         );
         throw var7;
      }
   }

   static boolean isSkipHipDigestParamFromExtraParamValidation(ThrottlesRule rolllingThrottlesRule) {
      if (rolllingThrottlesRule != null) {
         for (ThrottleRule throttle : rolllingThrottlesRule.getThrottleRuleMap().values()) {
            if (((RollingWindowThrottleRule)throttle).getLockType() == ThrottleRule.LockType.HIP) {
               return true;
            }
         }
      }

      return false;
   }

   public void setThrottleCreditScore(int throttleCreditScore) {
      this.throttleCreditScore = throttleCreditScore;
   }

   public int getThrottleCreditScore() {
      return this.throttleCreditScore;
   }

   public void addThrottlesRule(ThrottlesRule throttlesRule) {
      if (throttlesRule != null) {
         if (this.throttlesRuleMap == null) {
            this.throttlesRuleMap = new HashMap<>();
         }

         if (!this.dbCacheForServiceScopeThrottles && throttlesRule.getScope() == ThrottlesRule.Scopes.SERVICE) {
            this.dbCacheForServiceScopeThrottles = true;
         }

         List<ThrottlesRule> throttlesList = this.throttlesRuleMap.get(throttlesRule.getWindow());
         if (throttlesList == null) {
            throttlesList = new ArrayList<>();
            this.throttlesRuleMap.put(throttlesRule.getWindow(), throttlesList);
         }

         throttlesList.add(throttlesRule);
      }
   }

   public Map<ThrottlesRule.Windows, List<ThrottlesRule>> getThrottlesRuleMap() {
      return this.throttlesRuleMap;
   }

   public List<ThrottlesRule> getThrottlesRuleByWindow(ThrottlesRule.Windows window) {
      return this.throttlesRuleMap != null ? this.throttlesRuleMap.get(window) : null;
   }

   public boolean isThrottlingEnabled() {
      return this.throttlesRuleMap != null || this.dynamicThrottles;
   }

   public void enableDynamicThrottles() {
      this.dynamicThrottles = true;
   }

   public void disableDynamicThrottles() {
      this.dynamicThrottles = false;
   }

   public boolean isDynamicThrottlesEnabled() {
      return this.dynamicThrottles;
   }

   public boolean isDynamicURLRedirectionEnabled() {
      return this.dynamicURLRedirect;
   }

   public String getModule() {
      return this.module;
   }

   public String getSubModule() {
      return this.sub_module;
   }

   public String getOperation() {
      return this.operation;
   }

   private void initBlacklistRule(Element element) {
      Element blacklistElem = RuleSetParser.getFirstChildNodeByTagName(element, RuleSetParser.TagName.BLACKLIST_RULES.getValue());
      if (blacklistElem != null) {
         Element urlBlackListElem = RuleSetParser.getFirstChildNodeByTagName(blacklistElem, "url");
         if (urlBlackListElem != null) {
            this.blacklistedUrlRules = new ArrayList<>();

            for (Element blPath : RuleSetParser.getChildNodesByTagName(urlBlackListElem, "path")) {
               BlacklistRule urlBlacklistRule = new BlacklistRule(blPath.getAttribute("value"), blPath.getAttribute("operator"));
               this.blacklistedUrlRules.add(urlBlacklistRule);
            }
         }

         Element remoteIPElement = RuleSetParser.getFirstChildNodeByTagName(blacklistElem, "remoteip");
         if (remoteIPElement != null) {
            Element ipBlacklistCategory = RuleSetParser.getFirstChildNodeByTagName(remoteIPElement, "category");
            if (ipBlacklistCategory != null) {
               this.blockTorIPAccess = "tor".equalsIgnoreCase(ipBlacklistCategory.getAttribute("value"));
            }
         }
      }
   }

   public List<BlacklistRule> getUrlBlacklistRules() {
      return this.blacklistedUrlRules;
   }

   public boolean torIPBlockingEnabled() {
      return this.blockTorIPAccess;
   }

   private void initParameterRuleMap(Element element) {
      List<Element> paramElemList = RuleSetParser.getChildNodesByTagName(element, RuleSetParser.TagName.PARAM.getValue());
      if (paramElemList.size() > 0) {
         List<ParameterRule> deltaParamRules = paramElemList.size() > 0 ? new ArrayList<>() : null;

         for (Element paramEle : paramElemList) {
            String paramName = paramEle.getAttribute("name");
            if (!SecurityUtil.isValid(paramName)) {
               throw new RuntimeException("Parameter rule with empty param name not allowed for the URL '" + this.getPath() + "'\n");
            }

            ParameterRule paramRule = new ParameterRule(paramEle);
            this.addParamRule(paramRule, deltaParamRules);
         }

         this.addDeltaParamRule(deltaParamRules);
      }

      for (Element paramsElem : RuleSetParser.getChildNodesByTagName(element, "params")) {
         List<Element> orCriteriaElemList = RuleSetParser.getChildNodesByTagName(paramsElem, "or-criteria");
         if (orCriteriaElemList.size() > 0) {
            this.orCriteriaRules = new ArrayList<>(orCriteriaElemList.size());

            for (Element orCriteriaElem : orCriteriaElemList) {
               OrCriteriaRule orCriteriaRule = null;

               try {
                  orCriteriaRule = new OrCriteriaRule(orCriteriaElem, RuleSetParser.TagName.PARAM.getValue());
               } catch (RuntimeException var12) {
                  logger.log(
                     Level.SEVERE,
                     "Error Msg : {0}, URL path : {1}, Method : {2}, Operation-param : {3}, Operation-value : {4}",
                     new Object[]{var12.getMessage(), this.path, this.requestMethod, this.operationParam, this.operationValue}
                  );
                  throw new IAMSecurityException("INVALID_CONFIGURATION");
               }

               this.orCriteriaRules.add(orCriteriaRule);

               for (ParameterRule paramRule : orCriteriaRule.getParameterRules()) {
                  this.addParameterRule(paramRule, true);
               }
            }
         }

         for (Element paramElem : RuleSetParser.getChildNodesByTagName(paramsElem, RuleSetParser.TagName.PARAM.getValue())) {
            this.addParameterRule(new ParameterRule(paramElem), true);
         }
      }

      List<Element> nodeList = RuleSetParser.getChildNodesByTagName(element, RuleSetParser.TagName.PARAM_GROUP.getValue());
      if (nodeList.size() > 0) {
         for (int i = 0; i < nodeList.size(); i++) {
            Node paramGroupNode = nodeList.get(i);
            if (paramGroupNode.getNodeType() == 1) {
               Element paramGroupElement = (Element)paramGroupNode;
               String paramGroupName = paramGroupElement.getAttribute("name");
               if (!SecurityUtil.isValid(paramGroupName)) {
                  throw new RuntimeException("Empty param-group name not allowed for the URL '" + this.getPath() + "'\n");
               }

               if (this.paramGroupList.contains(paramGroupName)) {
                  throw new RuntimeException("Param group name '" + paramGroupName + "' for the URL '" + this.getPath() + "' is already defined");
               }

               this.paramGroupList.add(paramGroupName);
            }
         }
      }
   }

   public void addParamRule(ParameterRule paramRule, List<ParameterRule> deltaParamRules) {
      if (paramRule.isDeltaContent()) {
         deltaParamRules.add(paramRule);
      } else {
         this.addParameterRule(paramRule, true);
      }
   }

   public void addDeltaParamRule(List<ParameterRule> deltaParamRules) {
      if (deltaParamRules != null && deltaParamRules.size() > 0) {
         for (ParameterRule deltaParamRule : deltaParamRules) {
            this.addParameterRule(deltaParamRule, true);
         }
      }
   }

   private void initInputStreamRuleMap(Element element) {
      List<Element> list = RuleSetParser.getChildNodesByTagName(element, "inputstream");
      if (list.size() != 0) {
         if (list.size() > 1) {
            throw new RuntimeException("More than one inputstream configuration is not allowed for the URL : " + this.path);
         } else {
            if (list.size() == 1 && list.get(0).getNodeType() == 1) {
               Element paramEle = list.get(0);
               paramEle.setAttribute("name", "zoho-inputstream");
               ParameterRule paramRule = new ParameterRule(paramEle);
               String validationMode = paramEle.getAttribute("validation-mode");
               if (SecurityFilterProperties.InputStreamValidationMode.LOG.getMode().equals(validationMode)) {
                  paramRule.streamContentValidationMode = SecurityFilterProperties.InputStreamValidationMode.LOG;
               }

               this.addParameterRule(paramRule, true);
            }
         }
      }
   }

   private void initParamOrStreamRule(Element element) {
      List<Element> list = RuleSetParser.getChildNodesByTagName(element, RuleSetParser.TagName.PARAM_OR_STREAM.getValue());
      if (list.size() != 0) {
         if (list.size() > 1) {
            throw new RuntimeException("More than one <paramorstream> configuration is not allowed for the URL : " + this.path);
         } else if (this.hasInputStream()) {
            throw new RuntimeException(
               "Invalid inputstream configuration :: Either <inputstream> or <paramorstream> configuration should be used for the URL : " + this.path
            );
         } else {
            Element ele = list.get(0);
            ParameterRule paramRule = new ParameterRule(ele);
            paramRule.paramOrStreamConfig = true;
            this.addParameterRule(paramRule, true);
         }
      }
   }

   private void initProxyPolicies(Element element) {
      Element proxyPolicyEle = RuleSetParser.getFirstChildNodeByTagName(element, RuleSetParser.TagName.PROXY_POLICY.getValue());
      if (proxyPolicyEle != null) {
         String allowedServices = proxyPolicyEle.getAttribute("allowed-services");
         if (SecurityUtil.isValid(allowedServices)) {
            this.allowedServicesViaProxy = SecurityUtil.getStringAsList(allowedServices, ",");
         }
      }
   }

   private void initExtraParamRule(Element element) {
      List<Element> nodeList = RuleSetParser.getChildNodesByTagName(element, "extraparam");
      if (nodeList.size() != 0) {
         int nodeListLength = nodeList.size();
         if (nodeListLength == 1) {
            Node node = nodeList.get(0);
            if (node.getNodeType() == 1) {
               Element extraParamElement = (Element)node;
               this.extraParameterRule = new ParameterRule(extraParamElement);
            }
         } else if (nodeListLength > 1) {
            throw new RuntimeException("More than one extra param configuration found");
         }
      }
   }

   private void initUploadFileRuleMap(Element element) {
      List<Element> list = RuleSetParser.getChildNodesByTagName(element, "file");
      if (list.size() != 0) {
         for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getNodeType() == 1) {
               Element paramEle = list.get(i);
               if (!SecurityUtil.isValid(paramEle.getAttribute("name"))) {
                  throw new RuntimeException("File rule with empty file name not allowed for the URL '" + this.getPath() + "'\n");
               }

               UploadFileRule rule = new UploadFileRule(paramEle);
               this.addUploadFileRule(rule);
            }
         }
      }
   }

   private void initResponseRule(Element element) {
      List<Element> list = RuleSetParser.getChildNodesByTagName(element, "response");
      if (list != null) {
         if (list.size() == 1) {
            Element responseElement = list.get(0);
            this.responseRule = new ResponseRule(responseElement);
         } else if (list.size() != 0) {
            throw new RuntimeException("More than one response rule is not allowed");
         }
      }
   }

   private void initResponseHeaderRule(Element element) {
      List<Element> responseNodeList = RuleSetParser.getChildNodesByTagName(element, "response");
      if (responseNodeList.size() > 0 && responseNodeList.get(0).getNodeType() == 1) {
         Element responseElement = responseNodeList.get(0);
         if ("true".equalsIgnoreCase(responseElement.getAttribute("dynamic-cors-headers"))) {
            this.corsConfigType = ActionRule.CORSConfigType.DYNAMIC;
         }

         this.disableSafeHeaders = this.initExcludeHeaders("disable-safe-headers", responseElement);
         this.disableHeaders = this.initExcludeHeaders("disable-headers", responseElement);
         this.disableCacheHeaders = this.initExcludeHeaders("disable-cache-headers", responseElement);
         if (this.disableCacheHeaders.size() > 0 && this.isAuthenticationRequired()) {
            logger.log(Level.SEVERE, "Disabling Cache control related headers not allowed for authentication required url : {0}", this.path);
            throw new IAMSecurityException("INVALID_CONFIGURATION");
         }

         Element headersElement = RuleSetParser.getFirstChildNodeByTagName(responseElement, "headers");
         if (headersElement != null) {
            List<Element> headerList = RuleSetParser.getChildNodesByTagName(headersElement, "header");
            if (headerList.size() > 0) {
               for (int i = 0; i < headerList.size(); i++) {
                  if (headerList.get(i).getNodeType() == 1) {
                     Element headerElement = headerList.get(i);
                     if (!SecurityUtil.isValid(headerElement.getAttribute("name"))) {
                        throw new RuntimeException("ResponeHeaderRule with empty responseheader name not allowed for the URL '" + this.getPath() + "'\n");
                     }

                     String headerName = headerElement.getAttribute("name").trim();
                     String headerValue = headerElement.getAttribute("value").trim();
                     if (headerName.equals("Access-Control-Allow-Origin")) {
                        if (headerValue.equals("*") && !this.isPublicURL()) {
                           logger.log(
                              Level.SEVERE,
                              "authenticated URLs are not allowed to set \"Access-Control-Allow-Origin\"=\"*\" , try to opt other options to validate the Origin "
                           );
                           throw new IAMSecurityException("INVALID_CONFIGURATION");
                        }

                        this.corsConfigType = ActionRule.CORSConfigType.STATIC;
                     }

                     ResponseHeaderRule headerRule = new ResponseHeaderRule(headerElement);
                     if (SecurityUtil.isCSPHeader(headerName)) {
                        this.filterProps.resolveResponseHeaderValue(headerRule);
                     }

                     this.addResponseHeaderRule(headerRule);
                  }
               }
            }
         }
      }
   }

   private void initRequestHeaderRule(Element element) {
      Element requestElement = RuleSetParser.getFirstChildNodeByTagName(element, "request");
      if (requestElement != null) {
         this.initHeadersRule(requestElement);
      }
   }

   void initHeadersRule(Element element) {
      Element headersElement = RuleSetParser.getFirstChildNodeByTagName(element, "headers");
      if (headersElement != null) {
         for (Element headerElement : RuleSetParser.getChildNodesByTagName(headersElement, "header")) {
            String headerName = headerElement.getAttribute("name").trim();
            if (!SecurityUtil.isValid(headerName)) {
               throw new RuntimeException("REQUEST-HEADER : <header> with empty(\" \") or \"null\"  as a requestHeader name not allowed \n");
            }

            if ("cookie".equalsIgnoreCase(headerName) || "user-agent".equalsIgnoreCase(headerName)) {
               throw new RuntimeException(
                  "REQUEST-HEADER : \"cookie\" or \"user-agent\" headers shouldn't be defined under <header> section , they must be defined under specific tags of <cookies> or <user-agent> "
               );
            }

            HeaderRule headerRule = new GeneralRequestHeaderRule(headerElement);
            if (headerRule.getHeaderRule().isParamNameInRegex()) {
               this.requestHeaderMapWithRegexName.put(headerName, headerRule);
            } else {
               this.requestHeaderMapWithStrictName.put(headerName, headerRule);
               if (headerRule.getHeaderRule().getMinOccurrences() == 1) {
                  this.mandatoryRequestHeaders.add(headerName);
               }
            }

            this.addSecretHeaderRule(headerRule);
         }

         Element cookiesElement = RuleSetParser.getFirstChildNodeByTagName(headersElement, "cookies");
         if (cookiesElement != null) {
            this.setCookieRule(new CookieRequestHeaderRule(cookiesElement));
         }

         Element userAgentsElement = RuleSetParser.getFirstChildNodeByTagName(headersElement, "user-agent");
         if (userAgentsElement != null) {
            this.setUserAgentRule(new UserAgentRequestHeaderRule(userAgentsElement));
         }
      }
   }

   private List<String> initExcludeHeaders(String expression, Element element) {
      List<String> headers = new ArrayList<>();
      String disableheaders = element.getAttribute(expression);
      if (SecurityUtil.isValid(disableheaders)) {
         String[] disableHeadersArray = disableheaders.split(",");
         if (disableheaders.contains("all") && disableHeadersArray.length > 1) {
            throw new RuntimeException(
               "disable-safe-headers=\"all\" or disable-headers=\"all\" or disable-cache-headers=\"all\" with comma separated values not allowed in response header rule  \n"
            );
         }

         for (String header : disableHeadersArray) {
            headers.add(header.trim());
         }
      }

      return headers;
   }

   void preRequestHeadersCheck(HttpServletRequest request, SecurityFilterProperties securityFilterConfig) {
      if (request.getContentLength() != -1) {
         boolean isLearningMode = SecurityFilterProperties.RequestHeaderValidationMode.LEARNING == securityFilterConfig.getReqHeaderValidationMode();
         boolean isEnforcementMode = SecurityFilterProperties.RequestHeaderValidationMode.ENFORCEMENT == securityFilterConfig.getReqHeaderValidationMode();
         if (isEnforcementMode || isLearningMode) {
            HeaderRule contentLengthHeaderRule = this.getRequestHeaderRuleWithStrictName("content-length");
            if (contentLengthHeaderRule == null) {
               contentLengthHeaderRule = securityFilterConfig.getDefaultRequestHeaderRuleWithStrictName("content-length");
            }

            if (contentLengthHeaderRule != null) {
               ParameterRule paramRule = contentLengthHeaderRule.getHeaderRule();
               if (paramRule != null) {
                  try {
                     paramRule.checkForRange(request, "content-length", Integer.toString(request.getContentLength()));
                  } catch (IAMSecurityException var8) {
                     logger.log(
                        Level.SEVERE,
                        " REQUEST HEADER VALIDATION : validation failed for RequestHeader Name: {0}  :::: for URI {1} REASON: {2} PARAMRULE: {3} Value : {4} ",
                        new Object[]{"content-length", request.getRequestURI(), var8.getMessage(), var8.getParameterRule(), request.getContentLength()}
                     );
                     throw new IAMSecurityException(
                        "REQUEST_SIZE_MORE_THAN_ALLOWED_SIZE", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), "content-length"
                     );
                  }
               }
            }
         }
      }
   }

   public boolean hasDynamicParams() {
      return this.dynamicParams;
   }

   public final boolean validateCSRFToken(SecurityRequestWrapper request, HttpServletResponse response) {
      if (!this.isCSRFProtected()) {
         this.checkForCSRFQueryParam(request, this.filterProps.isAllowedCSRFParamInQS());
         if (this.isAPI()
            && (this.isCSRFCheckDisabledForGetApi() || this.filterProps.isCSRFCheckDisabledForGetApi())
            && "get".equalsIgnoreCase(request.getMethod())) {
            return true;
         }
      }

      if (this.isValidCSRFToken(request, response)) {
         SecurityUtil.checkCSRFSamesiteStrictTmpCookie(request, response);
         return true;
      } else {
         return false;
      }
   }

   private void checkForCSRFQueryParam(SecurityRequestWrapper request, boolean isAllowedCSRFParamInQS) {
      String queryString = request.getQueryStringForValidation();
      if (queryString != null) {
         String queryParam = this.filterProps.getCSRFParamName() + "=" + request.getParameterForValidation(this.filterProps.getCSRFParamName());
         if (queryString.indexOf(queryParam) != -1 && !isAllowedCSRFParamInQS) {
            logger.log(
               Level.SEVERE,
               "CSRF Parameter \"{0}\" should not be present in the URL querystring, it should be passed either as post parameter or request header",
               this.filterProps.getCSRFParamName()
            );
            throw new IAMSecurityException(
               "SENSITIVE_PARAM_NOT_ALLOWED_IN_QUERYSTRING",
               request.getRequestURI(),
               request.getRemoteAddr(),
               request.getHeader("Referer"),
               this.filterProps.getCSRFParamName(),
               SecurityUtil.SENSITIVE_PARAM_TYPE.CSRF,
               null
            );
         }
      }
   }

   private boolean isValidCSRFToken(SecurityRequestWrapper request, HttpServletResponse response) {
      String cookieName = SecurityUtil.isValid(SecurityUtil.getIAMStatelessCookie(request))
         ? SecurityUtil.getStatelessAuthCSRFCookieName(request)
         : SecurityUtil.getCSRFCookieName(request);
      String cookieValue = SecurityUtil.getCookie(request, cookieName);
      String paramValue = SecurityFilterProperties.getInstance(request).getSecurityProvider().getCSRFParameter(request, this);
      String oldCookieName = null;
      String oldCookieValue = null;
      if (cookieValue != null && !cookieValue.trim().isEmpty()) {
         if (paramValue != null && !paramValue.trim().isEmpty()) {
            if (SecurityFilterProperties.getInstance(request).isCSRFMigrationEnabled()) {
               oldCookieName = SecurityUtil.getOldCSRFCookieName(request);
               oldCookieValue = SecurityUtil.getCookie(request, oldCookieName);
            }

            if (cookieValue.equals(paramValue)) {
               if (SecurityFilterProperties.getInstance(request).isAuthCSRFDisabled()) {
                  return true;
               } else {
                  String ticket = SecurityUtil.getIAMAuthenticatedCookie(request);
                  if (!SecurityUtil.isValid(ticket)) {
                     return true;
                  } else if (SecurityUtil.isValidCurrentCSRFCookie(request, response, paramValue, ticket)) {
                     if (SecurityFilterProperties.getInstance(request).isCSRFMigrationEnabled()) {
                        if (paramValue.length() != 128) {
                           SecurityUtil.setCookie(request, response, oldCookieName, cookieValue, "https".equalsIgnoreCase(request.getScheme()));
                           SecurityUtil.setAuthCSRFCookieValue(request, response);
                        } else if (paramValue.length() == 128 && SecurityUtil.isValid(oldCookieValue)) {
                           Cookie ca = new Cookie(oldCookieName, "");
                           ca.setPath("/");
                           ca.setMaxAge(0);
                           response.addCookie(ca);
                        }
                     }

                     return true;
                  } else {
                     logger.log(Level.SEVERE, "CSRF Hacking attempt. INVALID USER TICKET");
                     return false;
                  }
               }
            } else if (SecurityFilterProperties.getInstance(request).isCSRFMigrationEnabled()
               && SecurityUtil.isValid(oldCookieValue)
               && oldCookieValue.equals(paramValue)) {
               return true;
            } else {
               if (SecurityFilterProperties.getInstance(request).isCSRFMigrationEnabled()) {
                  String ticket = SecurityUtil.getIAMAuthenticatedCookie(request);
                  if (ticket != null
                     && paramValue.length() == 36
                     && cookieValue.length() == 128
                     && SecurityUtil.isValidCurrentCSRFCookie(request, response, cookieValue, ticket)) {
                     logger.log(
                        Level.SEVERE,
                        "Auth CSRF Migation issue ::: csrf param : {0} , cookie : {1} ",
                        new Object[]{MaskUtil.getCSRFMaskedValue(paramValue), MaskUtil.getCSRFMaskedValue(cookieValue)}
                     );
                     throw new IAMSecurityException(
                        "MIGRATION_CSRF_COOKIE_PARAM_MISMATCH", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer")
                     );
                  }
               }

               logger.log(
                  Level.SEVERE,
                  "CSRF Hacking attempt. Cookie is not same as Param Value. IP {0}, PARAM {1}, CSRF COOKIE {2}, URL {3}",
                  new Object[]{
                     request.getRemoteAddr(), MaskUtil.getCSRFMaskedValue(paramValue), MaskUtil.getCSRFMaskedValue(cookieValue), request.getRequestURI()
                  }
               );
               return false;
            }
         } else {
            logger.log(
               Level.SEVERE,
               "CSRF Hacking attempt. Param Value is absent. IP {0}, CSRF COOKIE {1}, PARAMS {2}, URL {3}",
               new Object[]{
                  request.getRemoteAddr(), MaskUtil.getCSRFMaskedValue(cookieValue), PRINT(request.getParameterMap().keySet()), request.getRequestURI()
               }
            );
            return false;
         }
      } else if (SecurityUtil.isBrowserCookiesDisabled()) {
         throw new IAMSecurityException("BROWSER_COOKIES_DISABLED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"));
      } else {
         logger.log(
            Level.SEVERE,
            "CSRF Hacking attempt. Cookie Value is absent. IP {0}, CSRF COOKIE {1}, PARAM {2}, URL {3}",
            new Object[]{request.getRemoteAddr(), cookieValue, MaskUtil.getCSRFMaskedValue(paramValue), request.getRequestURI()}
         );
         return false;
      }
   }

   public void validate(SecurityRequestWrapper securedRequest, HttpServletResponse response) {
      if (this.filterProps.isReadOnlyMode() && !this.skipROCheck && this.isWriteOperation()) {
         throw new IAMSecurityException(
            "WRITE_OPERATION_NOT_ALLOWED", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
         );
      } else if (this.urlXSSValidation && SecurityUtil.detectXSS(securedRequest.getRequestURI())) {
         logger.log(Level.SEVERE, "XSS found in URL \"{0}\"s", securedRequest.getRequestURI());
         throw new IAMSecurityException("XSS_DETECTED", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer"));
      } else {
         this.authorizeProxyURL(securedRequest);
         if (this.isURLRestrictedViaImport && SecurityUtil.checkForSSRF(securedRequest)) {
            logger.log(
               Level.SEVERE,
               "User tries to import internally protected url \"{0}\" from IP \"{1}\", Actual User IP :\"{2}\"",
               new Object[]{securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("X-Forwarded-For")}
            );
            throw new IAMSecurityException(
               "LAN_ACCESS_DENIED", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
            );
         } else if (this.isInternal() && !this.isPrivateIP(securedRequest)) {
            logger.log(
               Level.SEVERE, "Internal URL \"{0}\" accessed by external IP {1}", new Object[]{securedRequest.getRequestURI(), securedRequest.getRemoteAddr()}
            );
            throw new IAMSecurityException(
               "INTERNAL_IP_ACCESS_ONLY", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
            );
         } else {
            if (this.isInternalOrTrusted() && !this.isPrivateIP(securedRequest)) {
               this.checkForTrustedIP(securedRequest);
            }

            if (this.isWebhookURL() && this.filterProps.getWebhookURLValidationMode() == SecurityFilterProperties.WebhookURLValidationMode.ERROR) {
               Enumeration<String> params = securedRequest.getParameterNames();
               if (params != null && params.hasMoreElements()) {
                  List<String> paramList = Collections.list(params);

                  for (String authorizationParam : SecurityUtil.PARAMS_TO_EXCLUDE_ON_WEBHOOK_ACCEES) {
                     if (paramList.contains(authorizationParam)) {
                        logger.log(
                           Level.SEVERE,
                           "Webhook URL \"{0}\" contains other(non webhook) authorization param {1}",
                           new Object[]{securedRequest.getRequestURI(), authorizationParam}
                        );
                        throw new IAMSecurityException(
                           "WEBHOOK_ACCESS_DENIED", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
                        );
                     }
                  }
               }

               for (String headerName : SecurityUtil.HEADERS_TO_EXCLUDE_ON_WEBHOOK_ACCEES) {
                  Enumeration<String> headerValues = securedRequest.getHeaders(headerName);
                  if (headerValues != null) {
                     while (headerValues.hasMoreElements()) {
                        String headerValue = headerValues.nextElement();
                        if (headerValue != null
                           && !this.filterProps.getAuthenticationProvider().isWebhookAuthHeader(securedRequest, this, headerName, headerValue)) {
                           logger.log(
                              Level.SEVERE,
                              "Webhook URL \"{0}\" contains other(non webhook) authorization header {1}",
                              new Object[]{securedRequest.getRequestURI(), headerName}
                           );
                           throw new IAMSecurityException(
                              "WEBHOOK_ACCESS_DENIED", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
                           );
                        }
                     }
                  }
               }
            }

            if (this.filterProps.isAuthenticationProviderConfigured()) {
               this.filterProps.getAuthenticationProvider().handleClientPortalRequest(securedRequest, response);
            }

            String ticket = SecurityUtil.getIAMAuthenticatedCookie(securedRequest);
            boolean doTrustedAndCSRFCheck = true;
            if (this.isSystemAuthOptional() && !SecurityUtil.isValid(ticket) && this.isSystemAuthExist(securedRequest)) {
               doTrustedAndCSRFCheck = false;
            }

            if (doTrustedAndCSRFCheck) {
               if (this.isTrusted()) {
                  this.checkForTrustedIP(securedRequest);
               }

               if (this.isCSRFProtected()) {
                  this.checkForCSRFQueryParam(securedRequest, false);
                  if (!this.validateCSRFToken(securedRequest, response)) {
                     throw new IAMSecurityException(
                        "INVALID_CSRF_TOKEN", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
                     );
                  }
               } else if (this.filterProps.isSetCSRFCookie() && this.isSetCSRFCookie()) {
                  if (!SecurityFilterProperties.getInstance(securedRequest).isAuthCSRFDisabled() && SecurityUtil.isValid(ticket)) {
                     this.validateAndSetAuthCSRFCookie(securedRequest, response, ticket);
                  } else if (!this.disableCSRFCookieAdditionForUnauthURL) {
                     String cookie = SecurityUtil.getCSRFCookie(securedRequest);
                     if (!SecurityUtil.isValid(cookie)) {
                        SecurityUtil.setCSRFCookie(securedRequest, response, null);
                     }
                  }
               }
            }
         }
      }
   }

   private void checkForTrustedIP(SecurityRequestWrapper securedRequest) {
      if (!SecurityUtil.isTrustedIP(securedRequest)) {
         logger.log(
            Level.SEVERE, "Trusted URL \"{0}\" accessed by external IP {1}", new Object[]{securedRequest.getRequestURI(), securedRequest.getRemoteAddr()}
         );
         throw new IAMSecurityException(
            "TRUSTED_IP_ACCESS_ONLY", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
         );
      }
   }

   private boolean isSystemAuthExist(HttpServletRequest request) {
      return this.isISCSystemAuthRequired() && SecurityUtil.isValid(SecurityUtil.getISCSignature(request))
         || this.isDCSystemAuthRequired() && SecurityUtil.isValid(SecurityUtil.getDCSignatureFromRequest(request));
   }

   private void authorizeProxyURL(SecurityRequestWrapper securedRequest) {
      String serverName = securedRequest.getHeader("ZSEC_PROXY_SERVER_NAME");
      String hostName = securedRequest.getHeader("host");
      if ("true".equalsIgnoreCase(securedRequest.getHeader("ZSEC_PROXY_REQUEST")) || SecurityUtil.isValid(serverName) && SecurityUtil.isValid(hostName)) {
         this.validateProxyRequestConfiguration(securedRequest);
         if (SecurityUtil.isValidList(this.allowedServicesViaProxy)) {
            try {
               SecurityFilterProperties filterProps = SecurityFilterProperties.getInstance(securedRequest);
               if (!filterProps.disableISCSignature() || !filterProps.isDevelopmentMode()) {
                  SecurityUtil.verifyISCSignature(securedRequest.getHeader("ZSEC_PROXY_SERVER_SIGNATURE"), this.allowedServicesViaProxy, securedRequest);
               }

               securedRequest.setProxyRequest(true);
            } catch (IAMSecurityException var5) {
               logger.log(
                  Level.SEVERE,
                  "ISC_SIGNATURE_NOT_PRESENT".equals(var5.getErrorCode())
                     ? "Security Proxy hacking attempt : Proxy RequestHeader \"ZSEC_PROXY_REQUEST\" sent in the actual request - URL :  \""
                        + securedRequest.getRequestURI()
                        + "\" from IP : \""
                        + securedRequest.getRemoteAddr()
                        + "\""
                     : "\"" + securedRequest.getHeader("ZSEC_PROXY_SERVER_NAME") + "\" - server not allowed to communicate with this service via Proxy"
               );
               throw new IAMSecurityException(
                  "UNAUTHORIZED_PROXY_REQUEST", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
               );
            }
         } else {
            if (!securedRequest.getValidatedRequestPath().equals(this.filterProps.getLoginPage()) || !this.isPrivateIP(securedRequest)) {
               logger.log(
                  Level.SEVERE,
                  "\"allowed-services\" not configured to allow url via security proxy for the request uri   \"{0}\"",
                  securedRequest.getRequestURI()
               );
               throw new IAMSecurityException(
                  "PROXYPOLICY_NOT_CONFIGURED", securedRequest.getRequestURI(), securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
               );
            }

            securedRequest.setProxyRequest(true);
         }

         securedRequest.setProxyInfo(
            new ProxyInfo(securedRequest.getRemoteUserIPAddr(), securedRequest.getRemoteAddr(), SecurityUtil.getServiceNameFromISCSignature(securedRequest))
         );
      }
   }

   private void validateProxyRequestConfiguration(SecurityRequestWrapper securedRequest) {
      if (this.blockProxyRequest) {
         logger.log(
            Level.SEVERE,
            "\" internal / scoped-services\"  url cannot be invoked via security proxy ::  the request uri   \"{0}\"",
            securedRequest.getRequestURI()
         );
         throw new IAMSecurityException(
            "PROXY_ACCESS_DENIED_INCOMPATIBLE_CONFIGURATION",
            securedRequest.getRequestURI(),
            securedRequest.getRemoteAddr(),
            securedRequest.getHeader("Referer")
         );
      }
   }

   private boolean isPrivateIP(SecurityRequestWrapper securedRequest) {
      if (IPUtil.isPrivateIP(securedRequest.getRemoteAddr())) {
         securedRequest.setInternalURL(true);
         return true;
      } else {
         return false;
      }
   }

   private void validateAndSetAuthCSRFCookie(SecurityRequestWrapper request, HttpServletResponse response, String ticket) {
      String csrfCookieName = request.isAuthenticatedViaStatelessCookie
         ? SecurityUtil.getStatelessAuthCSRFCookieName(request)
         : SecurityUtil.getCSRFCookieName(request);
      String csrfCookieValue = SecurityUtil.getCookie(request, csrfCookieName);
      if (SecurityUtil.isValid(csrfCookieValue)) {
         if (csrfCookieValue.length() != 128) {
            if (SecurityFilterProperties.getInstance(request).isCSRFMigrationEnabled()) {
               SecurityUtil.setCookie(
                  request, response, SecurityUtil.getOldCSRFCookieName(request), csrfCookieValue, "https".equalsIgnoreCase(request.getScheme())
               );
            }

            SecurityUtil.setAuthCSRFCookieValue(request, response);
         } else {
            String ticketInMap = SecurityUtil.getTicketFromCSRFTokenMap(csrfCookieValue, request.getServerName());
            if (ticketInMap != null) {
               if (!ticket.equals(ticketInMap)) {
                  SecurityUtil.setAuthCSRFCookieValue(request, response);
               }
            } else {
               String hash = SecurityUtil.generateAuthCSRFToken(request, response);
               if (SecurityUtil.isValid(hash)) {
                  if (!hash.equals(csrfCookieValue)) {
                     SecurityUtil.setAuthCSRFTokenToCookie(request, response, hash);
                  }

                  SecurityUtil.addAuthCSRFTokenToMap(hash, ticket, request.getServerName());
               }
            }
         }
      } else {
         SecurityUtil.setUnauthCSRFIfAuthCSRFCookieFails(request, response);
      }
   }

   String validateConfiguration(SecurityFilterProperties sfp) {
      if (this.isCSRFProtected()) {
         if (!this.isCSRFSupportedMethod() && !this.isAPI()) {
            return "CSRF parameter can't be passed otherthan POST/PUT/PATCH/DELETE methods in url : \n " + this.toString();
         }

         if (sfp.getCSRFCookieName() == null || "".equals(sfp.getCSRFCookieName())) {
            return "CSRF Cookie name is not configured :\n " + this.toString();
         }

         if (sfp.getCSRFParamName() == null || "".equals(sfp.getCSRFParamName())) {
            return "CSRF Parameter name is not configured :\n " + this.toString();
         }
      }

      if (this.isISC && !SecurityUtil.isValid(this.getISCScope())) {
         return "Invalid/empty iscscope configured";
      } else if (this.internalOrTrusted && (this.scopedServices == null || this.scopedServices.size() == 0)) {
         return "Scoped services not configured for internal or trusted url :\n " + this.toString();
      } else if (this.getRunAsGroupIdParam() != null && !SecurityUtil.isValid(this.getRunAsGroupTypeParam())) {
         return "Invalid/Empty runas-grouptype-param configured.";
      } else {
         List<String> errorMessages = new ArrayList<>();
         Map<String, ParameterRule> paramRules = this.getParameterRules();

         for (ParameterRule pr : paramRules.values()) {
            String result = pr.validateConfiguration(sfp);
            if (result != null) {
               errorMessages.add(result);
            }
         }

         Collection<UploadFileRule> rules = this.getUploadFileRuleList();
         if (rules != null) {
            for (UploadFileRule ufr : rules) {
               String result = ufr.validateConfiguration(sfp);
               if (result != null) {
                  errorMessages.add(result);
               }
            }
         }

         return errorMessages.size() > 0 ? this.convertToString(errorMessages) : null;
      }
   }

   private boolean isCSRFSupportedMethod() {
      String method = StringUtil.toLowerCase(this.requestMethod);
      return method.equals("post") || method.equals("put") || method.equals("patch") || method.equals("delete");
   }

   String convertToString(List<String> messages) {
      StringBuilder builder = new StringBuilder(this.toString());
      builder.append('\n');

      for (String message : messages) {
         builder.append('\n');
         builder.append(message);
      }

      builder.append('\n');
      return builder.toString();
   }

   public void validateRequestHeaders(SecurityRequestWrapper securedRequest, SecurityFilterProperties securityFilterConfig) {
      int validatedHeaders = 0;
      int totalHeaders = 0;
      int validatedCookies = 0;
      int totalCookies = 0;
      ExecutionTimer reqtimer = ExecutionTimer.startInstance();

      try {
         Cookie[] cookies = securedRequest.getCookies();
         if (cookies != null) {
            totalCookies = cookies.length;
            validatedCookies = this.validateCookies(cookies, securityFilterConfig, securedRequest);
         }

         if (securedRequest.getUserAgent() != null
            && SecurityFilterProperties.RequestHeaderValidationMode.DISABLE != securityFilterConfig.getReqHeaderValidationMode()) {
            UserAgentRequestHeaderRule defaultUserAgentRule = securityFilterConfig.getDefaultUserAgentRule();
            Enumeration<String> headerValues = securedRequest.getHeaders("user-agent");
            if ((this.userAgentRule != null || defaultUserAgentRule != null) && headerValues.hasMoreElements()) {
               this.validateUserAgent(securedRequest, this.userAgentRule, defaultUserAgentRule, headerValues.nextElement(), securityFilterConfig);
               validatedHeaders++;
            }
         }

         Enumeration<String> headerNames = securedRequest.getHeaderNames();
         List<String> validatedHeaderNames = new ArrayList<>();
         if (headerNames != null) {
            while (headerNames.hasMoreElements()) {
               boolean internalheader = false;
               String headerName = headerNames.nextElement();
               HeaderRule headerRule = null;
               totalHeaders++;

               try {
                  if (!securityFilterConfig.getRequestHeaderBlacklistRules().isEmpty()) {
                     for (BlacklistRule requestHeaderBlacklistRule : securityFilterConfig.getRequestHeaderBlacklistRules()) {
                        if (SecurityUtil.isBlacklisted(headerName, requestHeaderBlacklistRule)) {
                           logger.log(
                              Level.SEVERE,
                              "REQUEST HEADER VALIDATION: Blacklisted Request Header found, HeaderName: \"{0}\", Matched Blacklist Rule: \"{1}\", URL Path: \"{2}\"",
                              new Object[]{headerName, requestHeaderBlacklistRule, this.getPath()}
                           );
                           throw new IAMSecurityException(
                              "BLACKLISTED_REQUEST_HEADER", headerName, securedRequest.getRemoteAddr(), securedRequest.getHeader("Referer")
                           );
                        }
                     }
                  }

                  if (!"cookie".equals(headerName) && !"user-agent".equals(headerName)) {
                     if ((headerRule = securityFilterConfig.getInternalRequestHeaders().get(headerName)) != null) {
                        internalheader = true;
                     }

                     if (securityFilterConfig.getReqHeaderValidationMode() != SecurityFilterProperties.RequestHeaderValidationMode.DISABLE) {
                        if (headerRule == null) {
                           headerRule = this.getRequestHeaderRuleWithStrictName(headerName);
                        }

                        if (headerRule == null) {
                           headerRule = securityFilterConfig.getDefaultRequestHeaderRuleWithStrictName(headerName);
                        }

                        if (headerRule == null) {
                           headerRule = this.getMatchedHeaderRule(this.getRequestHeaderMapWithRegexName().values(), headerName);
                        }

                        if (headerRule == null) {
                           headerRule = this.getMatchedHeaderRule(securityFilterConfig.getDefaultRequestHeadersRuleWithRegexName().values(), headerName);
                        }

                        if (headerRule == null && !securityFilterConfig.isLearningMode()) {
                           logger.log(
                              Level.SEVERE,
                              " REQUEST HEADER VALIDATION : No Configuration found for HeaderName :::: {0} for URI {1}",
                              new Object[]{headerName, securedRequest.getRequestURI()}
                           );
                           if (securityFilterConfig.isEnforcementMode()) {
                              throw new IAMSecurityException("REQUEST_HEADER_NOT_CONFIGURED");
                           }
                        }
                     }

                     if (headerRule != null) {
                        this.validateRequestHeader(securedRequest, headerRule, headerName);
                        validatedHeaderNames.add(headerName);
                        validatedHeaders++;
                     }
                  }

                  securedRequest.storeHeader(headerName, securedRequest.getHeader(headerName), headerRule);
               } catch (IAMSecurityException var19) {
                  if (var19.getErrorCode().equals("BLACKLISTED_REQUEST_HEADER")) {
                     throw var19;
                  }

                  logger.log(
                     Level.SEVERE,
                     " REQUEST HEADER VALIDATION : validation failed for RequestHeader Name: {0} :::: for URI {1} REASON: {2} PARAMRULE: {3} ",
                     new Object[]{headerName, securedRequest.getRequestURI(), var19.getMessage(), var19.getParameterRule()}
                  );
                  if (internalheader && securityFilterConfig.isThrowExForInternalValidation
                     || !internalheader && (securityFilterConfig.isEnforcementMode() || securityFilterConfig.isLearningMode())) {
                     throw var19;
                  }

                  validatedHeaders++;
                  validatedHeaderNames.add(headerName);
               }
            }

            if (SecurityFilterProperties.RequestHeaderValidationMode.DISABLE != securityFilterConfig.getReqHeaderValidationMode()) {
               for (String mandatoryHeader : this.mandatoryRequestHeaders) {
                  if (!validatedHeaderNames.contains(mandatoryHeader)) {
                     logger.log(
                        Level.SEVERE,
                        " REQUEST HEADER VALIDATION : HEADER - \" {0} \" NOT FOUND for URI {1}",
                        new Object[]{mandatoryHeader, securedRequest.getRequestURI()}
                     );
                     if (securityFilterConfig.isEnforcementMode() || securityFilterConfig.isLearningMode()) {
                        throw new IAMSecurityException("REQUEST_HEADER_NOT_FOUND");
                     }
                  }
               }
            }
         }
      } finally {
         ZSEC_PERFORMANCE_ANOMALY.pushReqHeaderValidation(
            securedRequest.getRequestURI(), validatedHeaders + "/" + totalHeaders, validatedCookies + "/" + totalCookies, reqtimer
         );
      }
   }

   private int validateCookies(Cookie[] cookies, SecurityFilterProperties securityFilterConfig, SecurityRequestWrapper securedRequest) {
      int validatedCookies = 0;
      List<String> valiateCookieNames = new ArrayList<>();
      if (securityFilterConfig.getInternalCookieRule() != null || securityFilterConfig.getDefaultCookieRule() != null || this.cookieRule != null) {
         for (Cookie cookie : cookies) {
            if (this.validateCookie(securedRequest, cookie, securityFilterConfig)) {
               validatedCookies++;
               valiateCookieNames.add(cookie.getName());
            }
         }

         if (this.cookieRule != null) {
            for (String cookieName : this.cookieRule.getMandatoryCookieNames()) {
               if (!valiateCookieNames.contains(cookieName)) {
                  logger.log(
                     Level.SEVERE,
                     " REQUEST HEADER : COOKIE VALIDATION : COOKIE - \" {0} \" NOT FOUND for URI {1}",
                     new Object[]{cookieName, securedRequest.getRequestURI()}
                  );
                  throw new IAMSecurityException("COOKIE_NOT_FOUND");
               }
            }
         }
      }

      return validatedCookies;
   }

   void validateRequestHeader(SecurityRequestWrapper securedRequest, HeaderRule headerRule, String headerName) {
      Enumeration<String> headerValues = securedRequest.getHeaders(headerName);

      while (headerValues.hasMoreElements()) {
         String headerValue = headerValues.nextElement();
         headerRule.validate(securedRequest, headerValue);
      }
   }

   public boolean validateCookie(SecurityRequestWrapper securedRequest, Cookie cookie, SecurityFilterProperties securityFilterConfig) {
      CookieRequestHeaderRule defaultCookieRule = securityFilterConfig.getDefaultCookieRule();
      CookieRequestHeaderRule internalCookieRule = securityFilterConfig.getInternalCookieRule();
      String cookieName = cookie.getName();
      String cookieValue = cookie.getValue();
      boolean internalCookie = false;
      ParameterRule cookieParamRule = null;

      try {
         if (internalCookieRule != null) {
            cookieParamRule = internalCookieRule.getCookieMapWithStrictName().get(cookieName);
            if (cookieParamRule != null
               || cookieParamRule == null
                  && (cookieParamRule = this.getMatchedRule(internalCookieRule.getCookieMapWithRegexName().values(), cookieName)) != null) {
               internalCookie = true;
            }
         }

         if (securityFilterConfig.getReqHeaderValidationMode() != SecurityFilterProperties.RequestHeaderValidationMode.DISABLE) {
            if (cookieParamRule == null && this.cookieRule != null) {
               cookieParamRule = this.cookieRule.getCookieMapWithStrictName().get(cookieName);
            }

            if (cookieParamRule == null && defaultCookieRule != null) {
               cookieParamRule = defaultCookieRule.getCookieMapWithStrictName().get(cookieName);
            }

            if (cookieParamRule == null && this.cookieRule != null) {
               cookieParamRule = this.getMatchedRule(this.cookieRule.getCookieMapWithRegexName().values(), cookieName);
            }

            if (cookieParamRule == null && defaultCookieRule != null) {
               cookieParamRule = this.getMatchedRule(defaultCookieRule.getCookieMapWithRegexName().values(), cookieName);
            }

            if (cookieParamRule == null && !securityFilterConfig.isLearningMode()) {
               logger.log(
                  Level.SEVERE,
                  " REQUEST HEADER : COOKIE VALIDATION : No Configuration found :::: {0} for URI {1}",
                  new Object[]{cookieName, securedRequest.getRequestURI()}
               );
               if (securityFilterConfig.isEnforcementMode()) {
                  throw new IAMSecurityException("REQUEST_HEADER_NOT_CONFIGURED");
               }
            }
         }

         if (cookieParamRule != null) {
            if (cookieParamRule.isEmptyValueAllowed() && cookieValue.trim().length() == 0) {
               return true;
            } else {
               cookieParamRule.validateParamValue(securedRequest, cookieName, cookieValue, null);
               return true;
            }
         } else {
            return false;
         }
      } catch (IAMSecurityException var11) {
         logger.log(
            Level.SEVERE,
            " REQUEST HEADER :COOKIE VALIDATION : validation failed for Name: {0}  :::: for URI {1}  Reason: {2} PARAMRULE:{3} ",
            new Object[]{cookieName, securedRequest.getRequestURI(), var11.getMessage(), var11.getParameterRule()}
         );
         if ((!internalCookie || !securityFilterConfig.isThrowExForInternalValidation)
            && (internalCookie || !securityFilterConfig.isEnforcementMode() && !securityFilterConfig.isLearningMode())) {
            return true;
         } else {
            throw var11;
         }
      }
   }

   private ParameterRule getMatchedRule(Collection<ParameterRule> paramRules, String cookieName) {
      for (ParameterRule cookieWithRegexRule : paramRules) {
         if (SecurityUtil.matchPattern(cookieName, cookieWithRegexRule.getParamName(), this.filterProps)) {
            return cookieWithRegexRule;
         }
      }

      return null;
   }

   private HeaderRule getMatchedHeaderRule(Collection<HeaderRule> headerRules, String headerName) {
      for (HeaderRule headerRule : headerRules) {
         if (SecurityUtil.matchPattern(headerName, headerRule.getHeaderName(), this.filterProps)) {
            return headerRule;
         }
      }

      return null;
   }

   public void validateUserAgent(
      SecurityRequestWrapper securedRequest,
      UserAgentRequestHeaderRule strictUserAgentRule,
      UserAgentRequestHeaderRule defaultUserAgentRule,
      String userAgentValue,
      SecurityFilterProperties securityFilterConfig
   ) {
      UserAgent agent = securedRequest.getUserAgent();

      for (UserAgentRequestHeaderRule.USERAGENTTAG tag : UserAgentRequestHeaderRule.USERAGENTTAG.values()) {
         UserAgentRequestHeaderRule userAgentRule = null;

         try {
            String tagValue = null;
            double tagMinorVersion = 0.0;
            double tagMajorVersion = 0.0;
            switch (tag) {
               case BROWSER:
                  tagValue = agent.getBrowserName();
                  tagMajorVersion = agent.getBrowserMajorVersion();
                  tagMinorVersion = agent.getBrowserMinorVersion();
                  break;
               case OS:
                  tagValue = agent.getOsName();
                  tagMajorVersion = agent.getOsMajorVersion();
                  tagMinorVersion = agent.getOsMinorVersion();
                  break;
               case DEVICE:
                  tagValue = agent.getDeviceName();
            }

            if ("Other".equals(tagValue)) {
               logger.log(
                  Level.SEVERE,
                  " REQUEST HEADER VALIDATION : \"{0}\" :::: Name could not be detected \nOriginal user-agent \"{1}\" ",
                  new Object[]{tag, userAgentValue}
               );
            } else {
               if (strictUserAgentRule != null && strictUserAgentRule.contains(tag.getName())) {
                  userAgentRule = strictUserAgentRule;
               } else if (defaultUserAgentRule != null && defaultUserAgentRule.contains(tag.getName())) {
                  userAgentRule = defaultUserAgentRule;
               }

               if (userAgentRule == null) {
                  logger.log(
                     Level.SEVERE,
                     " REQUEST HEADER VALIDATION : No Configuration found for UserAgent component :::: {0} for URI {1}",
                     new Object[]{tag, securedRequest.getRequestURI()}
                  );
                  if (securityFilterConfig.isEnforcementMode()) {
                     throw new IAMSecurityException("REQUEST_HEADER_NOT_CONFIGURED");
                  }
               } else {
                  if (tagMajorVersion > -1.0 && tagMinorVersion > -1.0) {
                     String deviceType = null;
                     if (UserAgentRequestHeaderRule.USERAGENTTAG.DEVICE != tag) {
                        userAgentRule.validateVersions(tag.getName(), tagValue, tagMajorVersion, tagMinorVersion);
                     } else if (!"Other".equals(deviceType = agent.getDeviceType())) {
                        userAgentRule.validateDeviceType(securedRequest, deviceType);
                     } else {
                        logger.log(
                           Level.SEVERE,
                           " REQUEST HEADER VALIDATION : \"device\" :::: Device-family could not be detected \nOriginal user-agent \"{0}\" ",
                           new Object[]{userAgentValue}
                        );
                     }
                  } else {
                     logger.log(
                        Level.SEVERE,
                        " REQUEST HEADER VALIDATION : \"{0}\" :::: Major/Minor versions could not be detected \nOriginal user-agent \"{1}\" ",
                        new Object[]{tag, userAgentValue}
                     );
                  }

                  userAgentRule.validate(securedRequest, tag.getName(), tagValue);
               }
            }
         } catch (IAMSecurityException var18) {
            logger.log(
               Level.SEVERE,
               " REQUEST HEADER VALIDATION : validation failed for UserAgent component: {0}  :::: for URI {1} \nOriginalUserAgentValue : {2} \nReason: {3} \nPARAMRULE:{4} ",
               new Object[]{tag, securedRequest.getRequestURI(), userAgentValue, var18.getMessage(), var18.getParameterRule()}
            );
            if (securityFilterConfig.isEnforcementMode() || securityFilterConfig.isLearningMode()) {
               throw var18;
            }
         }
      }
   }

   public String toString() {
      String str = "ActionRule ::  Path : \"" + this.getPath() + "\"";
      if (SecurityUtil.isValid(this.requestMethod)) {
         str = str + " method :\"" + this.requestMethod + "\"";
      } else if (this.operationParam != null && this.operationParam.length() > 0) {
         str = str + " and action : \"" + this.operationParam + "=" + this.operationValue + "\"";
      }

      if (this.operationType != null) {
         str = str + " operation-type : \"" + this.operationType + "\"";
      }

      return str
         + "\" isCSRFProtected : \""
         + this.isCSRFProtected
         + "\" internal : \""
         + this.internal
         + "\" trusted : \""
         + this.trusted
         + "\" roles : \""
         + PRINT(this.roles)
         + "\" dynamicParams : \""
         + this.dynamicParams
         + "\" api : \""
         + this.isAPI
         + "\" isc : \""
         + this.isISC
         + "\" authentication : \""
         + this.authentication
         + "\" throwAllErrors : \""
         + this.throwAllErrors
         + "\" urlXSSValidation : \""
         + this.urlXSSValidation
         + "\" loginThrowError : \""
         + this.loginThrowError
         + " \"\" iscScope : \""
         + this.iscScope
         + "\" runAsGroupIdParam  : \""
         + this.runAsGroupIdParam
         + "\" runAsGroupTypeParam : \""
         + this.runAsGroupTypeParam
         + " \"isThrottlesConfigured : \""
         + this.isThrottlingEnabled()
         + " \"dynamic-throttles : \""
         + this.dynamicThrottles;
   }

   static String PRINT(Map map) {
      if (map != null && !map.isEmpty()) {
         String vv = "";

         for (Entry e : map.entrySet()) {
            vv = vv + "[" + e.getKey();
            if (e.getValue() instanceof String[]) {
               vv = vv + " = " + PRINT((String[])e.getValue());
            } else {
               vv = vv + " = " + e.getValue();
            }

            vv = vv + "]";
         }

         return " {" + vv + "} ";
      } else {
         return "";
      }
   }

   static String PRINT(String[] values) {
      String vv = "";
      if (values != null && values.length > 0) {
         for (String v : values) {
            vv = vv + "," + v;
         }

         return vv.substring(1);
      } else {
         return vv;
      }
   }

   static String PRINT(Set<String> keySet) {
      String printStr = "";
      if (keySet.size() <= 0) {
         return printStr;
      } else {
         for (String key : keySet) {
            printStr = printStr + "," + key;
         }

         return "{" + printStr.substring(1) + "}";
      }
   }

   public String getOperationType() {
      return this.operationType;
   }

   public boolean isWriteOperation() {
      return "write".equalsIgnoreCase(this.operationType)
         || "create".equalsIgnoreCase(this.operationType)
         || "update".equalsIgnoreCase(this.operationType)
         || "delete".equalsIgnoreCase(this.operationType);
   }

   public boolean isInternalOrTrusted() {
      return this.internalOrTrusted;
   }

   String getUrlUniquePath(String requestUri) {
      if ("dynamic".equals(this.urlType)) {
         requestUri = this.prefix == null ? this.path : this.prefix + this.path;
      }

      if (SecurityUtil.isValid(this.requestMethod) && SecurityUtil.isValid(this.operationParam) && SecurityUtil.isValid(this.operationValue)) {
         requestUri = requestUri + "?" + this.requestMethod + "&" + this.operationParam + "=" + this.operationValue;
      } else if (SecurityUtil.isValid(this.requestMethod)) {
         requestUri = requestUri + "?" + this.requestMethod;
      }

      return requestUri;
   }

   public Map<String, ResponseHeaderRule> getResponseHeaderRules() {
      return this.responseHeaderMap;
   }

   public ResponseHeaderRule getResponseHeaderRule(String headerName) {
      return this.responseHeaderMap.get(headerName);
   }

   private void addResponseHeaderRule(ResponseHeaderRule headerRule) {
      if (!this.responseHeaderMap.containsKey(headerRule.getHeaderName())) {
         this.responseHeaderMap.put(headerRule.getHeaderName(), headerRule);
      } else {
         throw new RuntimeException("Response Header rule '" + headerRule.getHeaderName() + "' for the URL '" + this.getPath() + "' already defined ");
      }
   }

   public ResponseRule getResponseRule() {
      return this.responseRule;
   }

   Map<String, HeaderRule> getRequestHeaderMapWithRegexName() {
      return this.requestHeaderMapWithRegexName;
   }

   Map<String, HeaderRule> getRequestHeaderMapWithStrictName() {
      return this.requestHeaderMapWithStrictName;
   }

   public Map<String, HeaderRule> getRequestHeadersMapWithRegexNameForAnalysis() {
      return Collections.unmodifiableMap(this.requestHeaderMapWithRegexName);
   }

   public Map<String, HeaderRule> getRequestHeadersMapWithStrictNameForAnalysis() {
      return Collections.unmodifiableMap(this.requestHeaderMapWithStrictName);
   }

   HeaderRule getRequestHeaderRuleWithStrictName(String headerName) {
      return this.requestHeaderMapWithStrictName.get(headerName);
   }

   HeaderRule getRequestHeaderRuleWithRegexName(String headerName) {
      return this.requestHeaderMapWithRegexName.get(headerName);
   }

   public List<String> getDisabledCacheHeaders() {
      return this.disableCacheHeaders;
   }

   public List<String> getDisabledSafeHeaders() {
      return this.disableSafeHeaders;
   }

   public List<String> getDisabledHeaders() {
      return this.disableHeaders;
   }

   void initializeParentVariables(ActionRule urlsActionRule) {
      if (urlsActionRule.prefix != null) {
         this.prefix = urlsActionRule.prefix;
      }

      for (ParameterRule urlsParamRule : urlsActionRule.getParamRuleMap().values()) {
         this.addParameterRule(urlsParamRule, false);
      }

      for (ParameterRule urlsParamNameRegexRule : urlsActionRule.getParamNameRegexRuleMap().values()) {
         this.addParameterRule(urlsParamNameRegexRule, false);
      }

      if (urlsActionRule.getOrCriteriaRules() != null) {
         if (this.orCriteriaRules == null) {
            this.orCriteriaRules = new ArrayList<>();
         }

         this.orCriteriaRules.addAll(urlsActionRule.getOrCriteriaRules());
      }

      Map<String, String> urlsCustomAttributes = urlsActionRule.customAttributes;
      if (urlsCustomAttributes != null) {
         if (this.customAttributes == null) {
            this.customAttributes = new HashMap<>();
         }

         for (Entry<String, String> customAttr : urlsCustomAttributes.entrySet()) {
            String customAttributeName = customAttr.getKey();
            if (!this.customAttributes.containsKey(customAttributeName)) {
               this.customAttributes.put(customAttributeName, customAttr.getValue());
            }
         }
      }

      for (UploadFileRule urlsUploadFileRule : urlsActionRule.getUploadFileRuleList()) {
         Map<String, UploadFileRule> urlFileRuleMap = urlsUploadFileRule.isNameRegex() ? this.fileRegexRuleMap : this.fileRuleMap;
         if (!urlFileRuleMap.containsKey(urlsUploadFileRule.getFieldName())) {
            long size = urlsUploadFileRule.getMaxSizeInKB() * 1028L;
            if (this.maxFileSize < size) {
               this.maxFileSize = size;
            }

            if (urlsUploadFileRule.isImportURL()) {
               this.containsImportContent = true;
            }

            this.addUploadFileRule(urlsUploadFileRule);
         }
      }

      if (this.fileUploadMaxSize != -1L) {
         this.maxFileSize = this.fileUploadMaxSize;
      }

      if (this.parseRequestBody || this.fileRuleMap.size() <= 0 && !this.hasInputStream()) {
         if (this.parseMultipartOffline && this.allFileRuleMap.size() <= 0) {
            throw new RuntimeException(
               "Invalid URL configuration :: Attribute 'parse-multipart-offline' should have atleast one file rule, URL path : '" + this.getPath() + "'\n"
            );
         } else if (!this.dynamicParseRequestBody || this.fileRuleMap.size() <= 0 && !this.hasInputStream()) {
            if (urlsActionRule.skipHipDigestParamFromExtraParamValidation) {
               this.skipHipDigestParamFromExtraParamValidation = true;
            }

            if (SecurityUtil.isValidMap(urlsActionRule.getThrottlesRuleMap())) {
               if (this.hasOldThrottleConfiguration) {
                  if (urlsActionRule.getThrottlesRuleMap().containsKey(ThrottlesRule.Windows.ROLLING)) {
                     ThrottlesRule urlsThrottles = urlsActionRule.getThrottlesRuleMap().get(ThrottlesRule.Windows.ROLLING).get(0);
                     ThrottlesRule urlThrottles = this.throttlesRuleMap.get(ThrottlesRule.Windows.ROLLING).get(0);
                     TreeMap<Long, ThrottleRule> urlThrottlesMap = urlThrottles.getThrottleRuleMap();

                     for (Entry<Long, ThrottleRule> mapEntry : urlsThrottles.getThrottleRuleMap().entrySet()) {
                        Long urlsDuration = mapEntry.getKey();
                        ThrottleRule urlsThrottle = mapEntry.getValue();
                        if (urlsThrottles.getScope() != urlThrottles.getScope()
                           && !urlsThrottles.getKey().equals(urlThrottles.getKey())
                           && (!urlThrottlesMap.containsKey(urlsDuration) || urlThrottlesMap.get(urlsDuration).getThreshold() > urlsThrottle.getThreshold())) {
                           urlThrottlesMap.put(urlsDuration, urlsThrottle);
                        }
                     }
                  }
               } else {
                  this.addCommonThrottlesRules(urlsActionRule.getThrottlesRuleMap());
               }
            }

            CookieRequestHeaderRule urls_crhr = urlsActionRule.getCookieRule();
            CookieRequestHeaderRule url_crhr = this.getCookieRule();
            if (urls_crhr != null) {
               if (url_crhr != null) {
                  for (String cookieRuleStrictName : urls_crhr.getCookieMapWithStrictName().keySet()) {
                     if (!url_crhr.getCookieMapWithStrictName().containsKey(cookieRuleStrictName)) {
                        url_crhr.getCookieMapWithStrictName().put(cookieRuleStrictName, urls_crhr.getCookieMapWithStrictName().get(cookieRuleStrictName));
                     }
                  }

                  for (String cookieRuleRegexName : urls_crhr.getCookieMapWithRegexName().keySet()) {
                     if (!url_crhr.getCookieMapWithRegexName().containsKey(cookieRuleRegexName)) {
                        url_crhr.getCookieMapWithRegexName().put(cookieRuleRegexName, urls_crhr.getCookieMapWithRegexName().get(cookieRuleRegexName));
                     }
                  }
               } else {
                  this.setCookieRule(urls_crhr);
               }
            }

            UserAgentRequestHeaderRule urls_uarhr = urlsActionRule.getUserAgentRule();
            UserAgentRequestHeaderRule url_uarhr = this.getUserAgentRule();
            if (urls_uarhr != null) {
               if (url_uarhr != null) {
                  for (String userAgentElement : urls_uarhr.getUserAgentRulesMap().keySet()) {
                     if (!url_uarhr.getUserAgentRulesMap().containsKey(userAgentElement)) {
                        url_uarhr.getUserAgentRulesMap().put(userAgentElement, urls_uarhr.getUserAgentRulesMap().get(userAgentElement));
                     }
                  }
               } else {
                  this.setUserAgentRule(urls_uarhr);
               }
            }

            for (HeaderRule requestHeaderRule : urlsActionRule.getRequestHeaderMapWithStrictName().values()) {
               if (!this.requestHeaderMapWithStrictName.containsKey(requestHeaderRule.getHeaderName())) {
                  this.requestHeaderMapWithStrictName.put(requestHeaderRule.getHeaderName(), requestHeaderRule);
                  if (requestHeaderRule.getHeaderRule().getMinOccurrences() == 1) {
                     this.mandatoryRequestHeaders.add(requestHeaderRule.getHeaderName());
                  }

                  this.addSecretHeaderRule(requestHeaderRule);
               }
            }

            for (HeaderRule requestHeaderRulex : urlsActionRule.getRequestHeaderMapWithRegexName().values()) {
               if (!this.requestHeaderMapWithRegexName.containsKey(requestHeaderRulex.getHeaderName())) {
                  this.requestHeaderMapWithRegexName.put(requestHeaderRulex.getHeaderName(), requestHeaderRulex);
               }
            }

            if (this.disableCacheHeaders == null && urlsActionRule.getDisabledCacheHeaders() != null) {
               this.disableCacheHeaders = new ArrayList<>();
               this.disableCacheHeaders.addAll(urlsActionRule.getDisabledCacheHeaders());
            }

            if (this.disableSafeHeaders.size() == 0) {
               this.disableSafeHeaders.addAll(urlsActionRule.getDisabledSafeHeaders());
            }

            if (this.disableSafeHeaders.contains("all")) {
               this.filterProps.disableAllSafeHeaders(this.disableSafeHeaders);
            }

            if (!this.disableHeaders.contains("all")) {
               for (ResponseHeaderRule headerRule : urlsActionRule.getResponseHeaderRules().values()) {
                  String headerName = headerRule.getHeaderName().trim();
                  String headerValue = headerRule.getHeaderValue().trim();
                  if (!this.responseHeaderMap.containsKey(headerName)
                     && !this.disableSafeHeaders.contains(headerName)
                     && !this.disableHeaders.contains(headerName)) {
                     if (headerName.equals("Access-Control-Allow-Origin") && this.corsConfigType == ActionRule.CORSConfigType.NONE) {
                        if (headerValue.equals("*") && !this.isPublicURL()) {
                           logger.log(
                              Level.SEVERE,
                              "Urls level Response header must not set \"Access-Control-Allow-Origin\"=\"*\" , try to opt other options to validate the Origin"
                           );
                           throw new IAMSecurityException("INVALID_CONFIGURATION");
                        }

                        this.corsConfigType = ActionRule.CORSConfigType.STATIC;
                     }

                     this.responseHeaderMap.put(headerName, headerRule);
                  }
               }

               if (this.corsConfigType == ActionRule.CORSConfigType.NONE && urlsActionRule.corsConfigType == ActionRule.CORSConfigType.DYNAMIC) {
                  this.corsConfigType = ActionRule.CORSConfigType.DYNAMIC;
               }

               if (urlsActionRule.getResponseRule() != null) {
                  if (this.responseRule == null) {
                     this.responseRule = urlsActionRule.getResponseRule();
                  } else if (this.responseRule.getResponseLogRule() == null) {
                     this.responseRule.setResponseLogRule(urlsActionRule.getResponseRule().getResponseLogRule());
                  }
               }
            }

            if (this.disableHeaders.size() == 0) {
               this.disableHeaders.addAll(urlsActionRule.getDisabledHeaders());
            }

            if (this.allowedServicesViaProxy == null) {
               this.allowedServicesViaProxy = urlsActionRule.allowedServicesViaProxy;
            }
         } else {
            throw new RuntimeException(
               "Invalid URL configuration :: Attribute 'dynamic-parse-request-body' should not be used for URL's having <file> or <inputstream> rule configuration, URL path : '"
                  + this.getPath()
                  + "'\n"
            );
         }
      } else {
         throw new RuntimeException(
            "Invalid URL configuration :: Attribute 'parse-request-body' should not be used for URL's having <file> or <inputstream> rule configuration, URL path : '"
               + this.getPath()
               + "'\n"
         );
      }
   }

   protected void addCommonThrottlesRules(Map<ThrottlesRule.Windows, List<ThrottlesRule>> commonThrottlesRuleMap) {
      if (this.throttlesRuleMap == null) {
         this.throttlesRuleMap = commonThrottlesRuleMap;
      } else {
         for (Entry<ThrottlesRule.Windows, List<ThrottlesRule>> mapEntry : commonThrottlesRuleMap.entrySet()) {
            ThrottlesRule.Windows window = mapEntry.getKey();
            List<ThrottlesRule> commonThrottlesList = mapEntry.getValue();
            if (!this.throttlesRuleMap.containsKey(window)) {
               this.throttlesRuleMap.put(window, commonThrottlesList);
            } else {
               List<ThrottlesRule> urlThrottlesList = this.throttlesRuleMap.get(window);

               for (ThrottlesRule commonThrottles : commonThrottlesList) {
                  if (!this.isCommonThrottlesOverRiddenByUrlThrottles(commonThrottles, urlThrottlesList)) {
                     urlThrottlesList.add(commonThrottles);
                  }
               }
            }
         }
      }
   }

   private boolean isCommonThrottlesOverRiddenByUrlThrottles(ThrottlesRule commonThrottles, List<ThrottlesRule> urlThrottlesList) {
      for (ThrottlesRule urlThrottles : urlThrottlesList) {
         if (commonThrottles.getScope() == urlThrottles.getScope() && commonThrottles.getKey().equals(urlThrottles.getKey())) {
            return true;
         }
      }

      return false;
   }

   private void addSecretHeaderRule(HeaderRule headerRule) {
      ParameterRule hrRule = headerRule.getHeaderRule();
      if (hrRule.isSecret()) {
         this.secretRequestHeaders.add(headerRule.getHeaderName());
      } else if (hrRule.isMaskingRequiredPartially()) {
         this.partialMaskingReqHeaderRuleMap.put(hrRule.getParamName(), hrRule);
      }
   }

   void initializeParamGroups(ActionRule urlsActionRule) {
      List<ParameterRule> deltaParamRules = new ArrayList<>();
      if (this.paramGroupList.isEmpty()) {
         this.paramGroupList = urlsActionRule.getParamGroupList();
      } else if (!urlsActionRule.getParamGroupList().isEmpty()) {
         for (String paramGroupName : urlsActionRule.getParamGroupList()) {
            if (!this.paramGroupList.contains(paramGroupName)) {
               this.paramGroupList.add(paramGroupName);
            }
         }
      }

      for (String paramGroupNamex : this.paramGroupList) {
         List<ParameterRule> paramRules = this.filterProps.getParamGroupRules(paramGroupNamex);
         if (paramRules == null) {
            throw new RuntimeException("Param Group rule for the name '" + paramGroupNamex + "' is not defined, URL Path : " + this.path);
         }

         for (ParameterRule paramRule : paramRules) {
            this.addParameterRule(paramRule, false);
         }

         List<OrCriteriaRule> criteriaRules = this.filterProps.getParamGroupCriteriaRules(paramGroupNamex);
         if (criteriaRules != null) {
            this.orCriteriaRules = (List<OrCriteriaRule>)(this.orCriteriaRules == null ? new ArrayList<>() : this.orCriteriaRules);
            this.orCriteriaRules.addAll(criteriaRules);
         }
      }

      this.addDeltaParamRule(deltaParamRules);
   }

   public boolean isWebhookURL() {
      return this.isWebhookURL;
   }

   public boolean isWebhookAccessAllowed() {
      return this.isWebhookSupported;
   }

   public boolean isGetAccessForWebhookAllowed() {
      return this.isWebhookSupported;
   }

   public List<String> getAccessMethodsForWebhook() {
      return this.webhookAccessMethods;
   }

   public CookieRequestHeaderRule getCookieRule() {
      return this.cookieRule;
   }

   void setCookieRule(CookieRequestHeaderRule cookieRule) {
      this.cookieRule = cookieRule;
   }

   public UserAgentRequestHeaderRule getUserAgentRule() {
      return this.userAgentRule;
   }

   void setUserAgentRule(UserAgentRequestHeaderRule userAgentRule) {
      this.userAgentRule = userAgentRule;
   }

   public List<String> getAllowedServicesViaProxy() {
      return this.allowedServicesViaProxy;
   }

   public void setAllowedServicesViaProxy(List<String> allowedServices) {
      this.allowedServicesViaProxy = allowedServices;
   }

   boolean checkForSystemAuthentication(HttpServletRequest request) {
      try {
         return this.isDCSystemAuthRequired()
            ? SecurityUtil.verifyDCSignature((SecurityRequestWrapper)request)
            : SecurityUtil.verifyISCSignature(SecurityUtil.getISCSignature(request), this.scopedServices, (SecurityRequestWrapper)request);
      } catch (IAMSecurityException var3) {
         if ("required".equals(this.getSystemAuth())) {
            throw var3;
         } else {
            logger.log(
               Level.SEVERE,
               "System authentication failed for the system-auth=\"optional\" enabled URL : \"{0}\", Error : {1}",
               new Object[]{request.getRequestURI(), var3.getMessage()}
            );
            return false;
         }
      }
   }

   void setJSONSecretParam(JSONTemplateRule templateRule) {
      if (!this.hasJSONSecretParam && templateRule != null && (templateRule.hasSecretParam() || this.filterProps.getSecretRequestParamsFromProperty() != null)) {
         this.hasJSONSecretParam = true;
      }
   }

   public boolean isEnabledDynamicCorsHeaders() {
      return this.corsConfigType == ActionRule.CORSConfigType.STATIC
         ? false
         : this.corsConfigType == ActionRule.CORSConfigType.DYNAMIC || this.filterProps.corsConfigType == ActionRule.CORSConfigType.DYNAMIC;
   }

   boolean isPartsConfiguredForMultipart() {
      return this.isPartsConfiguredForMultipart;
   }

   public String getUrlType() {
      return this.urlType;
   }

   public String getTempFileNamePathAttribute() {
      if (this.tempFileNamePathAttribute == null) {
         this.tempFileNamePathAttribute = TempFileName.trimPath(this.getPath());
      }

      return this.tempFileNamePathAttribute;
   }

   public String getAllowAccessFor() {
      return this.allowAccessFor;
   }

   public String getDescription() {
      return this.description;
   }

   public boolean skipInputstreamValidation() {
      return this.skipInputstreamValidation;
   }

   public boolean fileUploadAfterAuthentication() {
      return this.fileUploadAfterAuthentication;
   }

   public void setAppHttpAPI(WAFAppHttpAPI httpAPI) {
      this.appHttpAPI = httpAPI;
   }

   public WAFAppHttpAPI getAppHttpAPI() {
      return this.appHttpAPI;
   }

   static enum CORSConfigType {
      STATIC,
      DYNAMIC,
      NONE;
   }

   static enum ImpactType {
      STATIC,
      DYNAMIC;
   }
}
