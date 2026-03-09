package com.adventnet.iam.security;

import com.adventnet.iam.xss.XSSUtil;
import com.zoho.security.cache.CacheConfiguration;
import com.zoho.security.rule.ExceptionRule;
import com.zoho.security.validator.url.URLValidatorRule;
import com.zoho.security.validator.zip.ZipSanitizerRule;
import com.zoho.waf.util.StringUtil;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.transform.stream.StreamSource;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class RuleSetParser {
   private static final Logger LOGGER = Logger.getLogger(RuleSetParser.class.getName());

   public static void initSecurityRules(SecurityFilterProperties filterProps, File file) throws Exception {
      Document document = parseXmlFile(file);
      Element root = document.getDocumentElement();
      isValidSecurityXML(root, file);
      initProperties(filterProps, root);
      initRegexPattern(filterProps, root, file.getName());
      initParamGroups(filterProps, root);
      initURLRuleSet(filterProps, root, file);
      parseXssPattern(filterProps, root);
      initContentTypes(filterProps, root);
      initJSONKeyGroups(filterProps, root);
      initJSONTemplateRule(filterProps, root, file);
      initTemplateRule(filterProps, root, file);
      initExtraParamRule(filterProps, root);
      initExtraJSONKeyRule(filterProps, root);
      initDefaultParams(filterProps, root, file);
      initProxyURLs(filterProps, root);
      initProxyPolicies(filterProps, root, file.getName());
      initInternalRequestHeaders(filterProps, root, file.getName());
      initDefaultRequestHeaders(filterProps, root);
      initBlacklistRule(filterProps, root);
      initSafeResponseHeaders(filterProps, root);
      initDefaultResponseHeaders(filterProps, root);
      initURLValidatorRule(filterProps, root, file);
      initXMLSchema(filterProps, root, file);
      initCacheConfigurations(root, filterProps);
      initZipSanitizerRule(filterProps, root, file);
      initThrottlesRule(filterProps, root, file);
      initPiiDetectorRule(filterProps, root, file);
      initContentTypesRule(filterProps, root, file);
      initExceptionsRule(filterProps, root, file);
      initEncryptionProtectionRule(filterProps, root, file);
      initMetaDataRemovalPolicy(filterProps, root);
   }

   private static void isValidSecurityXML(Element root, File file) throws Exception {
      String schemaLocation = root.getAttribute("xsi:noNamespaceSchemaLocation");
      File schemaFile = new File(file.getParentFile(), schemaLocation);
      if (!schemaFile.isFile()) {
         schemaFile = new File(SecurityUtil.getSecurityConfigurationDir(), "security.xsd");
         LOGGER.log(Level.INFO, "Schema Location not found for the Security XML file: {0}, Hence Validating using security.xsd", file.getName());
      } else {
         LOGGER.log(Level.INFO, "Validating file {0} with schema {1}", new Object[]{file.getName(), schemaFile.getName()});
      }

      SecurityUtil.validateXMLWithXSD(file, new StreamSource(schemaFile));
   }

   private static void initEncryptionProtectionRule(SecurityFilterProperties securityFilterProperties, Element securityElement, File securityXMLFile) throws Exception {
      List<Element> encryptionProtectionsRuleElems = getChildNodesByTagName(securityElement, "encryption-protections");
      if (!encryptionProtectionsRuleElems.isEmpty()) {
         for (Element encryptionProtectionRuleElem : encryptionProtectionsRuleElems) {
            for (Element encryptionRuleElem : getChildNodesByTagName(encryptionProtectionRuleElem, "encryption-protection")) {
               securityFilterProperties.addEncryptionProtectionRule(new EncryptionProtectionRule(encryptionRuleElem));
            }
         }
      }
   }

   private static void initThrottlesRule(SecurityFilterProperties securityFilterProperties, Element securityElement, File securityXMLFile) {
      List<Element> throttlesList = getChildNodesByTagName(securityElement, "throttles");
      if (SecurityUtil.isValid(throttlesList)) {
         for (Element throttles : throttlesList) {
            if (ThrottlesRule.Scopes.SERVICE.name().equals(throttles.getAttribute("scope"))) {
               if (securityFilterProperties.isDisabledServiceURLThrottles()) {
                  continue;
               }

               if (securityFilterProperties.isConvertServiceScopeThrottlesIntoAppserverScope()) {
                  throttles.setAttribute("scope", ThrottlesRule.Scopes.APPSERVER.name());
               }
            }

            try {
               securityFilterProperties.addCommonThrottlesRule(new ThrottlesRule(throttles));
            } catch (Exception var7) {
               LOGGER.log(Level.SEVERE, "SecurityMisConfiguration in parsing common <throttles> element. File: {0}", new Object[]{securityXMLFile.getName()});
               throw var7;
            }
         }
      }
   }

   private static void initZipSanitizerRule(SecurityFilterProperties filterProps, Element root, File file) {
      if (getFirstChildNodeByTagName(root, RuleSetParser.TagName.ZIP_SANITIZER.value) != null) {
         throw new RuntimeException("<zip-sanitizer> element's should be enclosed with <zip-sanitizers> element in file :" + file.getName());
      } else {
         for (Element zipsanitizersElement : getChildNodesByTagName(root, RuleSetParser.TagName.ZIP_SANITIZERS.value)) {
            for (Element zipsanitizerElement : getChildNodesByTagName(zipsanitizersElement, RuleSetParser.TagName.ZIP_SANITIZER.value)) {
               ZipSanitizerRule zipRule = new ZipSanitizerRule(zipsanitizerElement);
               filterProps.addZipSanitizerRule(zipRule);
            }
         }
      }
   }

   private static void initCacheConfigurations(Element root, SecurityFilterProperties filterProps) {
      List<Element> elements = getChildNodesByTagName(root, RuleSetParser.TagName.CACHE_CONFIGURATIONS.value);
      if (elements.size() != 0) {
         if (elements.size() > 1) {
            throw new RuntimeException("Multiple <cache-configurations> elements are not allowed");
         } else {
            elements = getChildNodesByTagName(elements.get(0), RuleSetParser.TagName.CACHE_CONFIGURATION.value);
            CacheConfiguration cacheConfiguration = null;

            for (Element element : elements) {
               cacheConfiguration = new CacheConfiguration(element);
               if (!cacheConfiguration.credentialsProvided() && !cacheConfiguration.isSasDependant()) {
                  if (cacheConfiguration.getConfigurationType() == CacheConfiguration.ConfigurationType.REDIS_SENTINEL) {
                     filterProps.setCacheConfigurationCredentials(cacheConfiguration, cacheConfiguration.getMasterName());
                  } else {
                     if (cacheConfiguration.getClusterIP() == null) {
                        throw new RuntimeException("Cluster IP must be configured for On Premise services");
                     }

                     filterProps.setCacheConfigurationCredentials(cacheConfiguration, cacheConfiguration.getClusterIP());
                  }
               }

               filterProps.addCacheConfiguration(cacheConfiguration);
            }
         }
      }
   }

   private static void initXMLSchema(SecurityFilterProperties filterProps, Element root, File file) {
      NodeList nodelist = root.getElementsByTagName(RuleSetParser.TagName.XML_SCHEMA.value);

      for (int i = 0; i < nodelist.getLength(); i++) {
         Node node = nodelist.item(i);
         if (node.getNodeType() == 1) {
            Element xmlSchemaElement = (Element)nodelist.item(i);
            XMLSchemaRule schemaRule = new XMLSchemaRule(xmlSchemaElement);
            filterProps.addXMLSchemaRule(schemaRule.getName(), schemaRule);
         }
      }
   }

   private static void initURLValidatorRule(SecurityFilterProperties filterProps, Element root, File file) {
      if (getChildNodesByTagName(root, RuleSetParser.TagName.URL_VALIDATOR.value).size() > 0) {
         throw new RuntimeException("<url-validator> element's should be enclosed with <url-validators> element in file :" + file.getName());
      } else {
         for (Element urlValidatorsElement : getChildNodesByTagName(root, RuleSetParser.TagName.URL_VALIDATORS.value)) {
            URLValidatorRule parentUrlValidatorsRule = new URLValidatorRule(urlValidatorsElement);

            for (Element urlValidatorElement : getChildNodesByTagName(urlValidatorsElement, RuleSetParser.TagName.URL_VALIDATOR.value)) {
               filterProps.addURLValidatorRule(urlValidatorElement, parentUrlValidatorsRule);
            }
         }
      }
   }

   private static void initSafeResponseHeaders(SecurityFilterProperties filterProps, Element root) {
      initHeaders(filterProps, root, "secure-headers");
      initHeaders(filterProps, root, "download-headers");
      initHeaders(filterProps, root, "json-headers");
      initHeaders(filterProps, root, "cache-headers");
      initHeaders(filterProps, root, "connection-headers");
   }

   private static void initHeaders(SecurityFilterProperties filterProps, Element root, String tagName) {
      NodeList nodeList = root.getElementsByTagName(tagName);
      if (nodeList.getLength() > 0 && nodeList.item(0).getNodeType() == 1) {
         Element rElement = (Element)nodeList.item(0);
         NodeList headerList = rElement.getElementsByTagName("header");
         Map<String, ResponseHeaderRule> responseHeaderRuleMap = new HashMap<>();

         for (int i = 0; i < headerList.getLength(); i++) {
            Node node = headerList.item(i);
            if (node.getNodeType() == 1) {
               Element element = (Element)node;
               ResponseHeaderRule rule = new ResponseHeaderRule(element);
               responseHeaderRuleMap.put(rule.getHeaderName(), rule);
            }
         }

         filterProps.addSafeResponseHeaderRule(tagName, responseHeaderRuleMap);
      }
   }

   private static void initDefaultResponseHeaders(SecurityFilterProperties filterProps, Element root) {
      NodeList nodeList = root.getElementsByTagName("default-response-headers");
      if (nodeList.getLength() > 0 && nodeList.item(0).getNodeType() == 1) {
         Element rElement = (Element)nodeList.item(0);
         List<Element> headerList = getChildNodesByTagName(rElement, "header");
         if (headerList.size() > 0) {
            for (int i = 0; i < headerList.size(); i++) {
               if (headerList.get(i).getNodeType() == 1) {
                  Element element = headerList.get(i);
                  if (!SecurityUtil.isValid(element.getAttribute("name"))) {
                     throw new RuntimeException("Default responseHeaderRule with empty responseheader name not allowed  \n");
                  }

                  String headerName = element.getAttribute("name").trim();
                  String headerValue = element.getAttribute("value").trim();
                  if (headerName.equals("Access-Control-Allow-Origin")) {
                     if (headerValue.equals("*")) {
                        LOGGER.log(
                           Level.SEVERE,
                           "Default Response header must not set \"Access-Control-Allow-Origin\"=\"*\" , try to opt other options to validate the Origin"
                        );
                        throw new IAMSecurityException("INVALID_CONFIGURATION");
                     }

                     filterProps.corsConfigType = ActionRule.CORSConfigType.STATIC;
                  }

                  ResponseHeaderRule headerRule = new ResponseHeaderRule(element);
                  if (SecurityUtil.isCSPHeader(headerName)) {
                     filterProps.resolveResponseHeaderValue(headerRule);
                  }

                  filterProps.addDefaultResponseHeaderRule(headerRule);
               }
            }
         }

         String disableSafeheaders = rElement.getAttribute("disable-safe-headers");
         filterProps.disableDefaultSafeHeaders(disableSafeheaders);
         if ("true".equalsIgnoreCase(rElement.getAttribute("dynamic-cors-headers"))) {
            filterProps.corsConfigType = ActionRule.CORSConfigType.DYNAMIC;
         }
      }
   }

   private static void initInternalRequestHeaders(SecurityFilterProperties filterProps, Element root, String fileName) {
      Element internalElement = getFirstChildNodeByTagName(root, RuleSetParser.TagName.INTERNAL_REQUEST_HEADER_TAG.getValue());
      if (internalElement != null) {
         for (Element headerElement : getChildNodesByTagName(internalElement, "header")) {
            String headerName = headerElement.getAttribute("name").trim();
            if (!SecurityUtil.isValid(headerName)) {
               throw new RuntimeException("REQUEST-HEADER : <header> with empty(\" \") or \"null\"  as a requestHeader name not allowed \n");
            }

            HeaderRule headerRule = new GeneralRequestHeaderRule(headerElement);
            filterProps.getInternalRequestHeaders().put(headerName, headerRule);
            ParameterRule hrRule = headerRule.getHeaderRule();
            if (hrRule.isMaskingEnabled()) {
               if (hrRule.isMaskingRequiredPartially()) {
                  filterProps.getPartialMaskingInternalReqHeaderRules().add(hrRule);
               } else {
                  filterProps.getInternalSecretRequestHeaders().add(headerName);
               }
            }
         }

         Element cookiesElement = getFirstChildNodeByTagName(internalElement, "cookies");
         if (cookiesElement != null) {
            filterProps.setInternalCookieRule(new CookieRequestHeaderRule(cookiesElement));
         }
      }
   }

   private static void initBlacklistRule(SecurityFilterProperties filterProps, Element element) {
      Element blacklistElem = getFirstChildNodeByTagName(element, RuleSetParser.TagName.BLACKLIST_RULES.getValue());
      if (blacklistElem != null) {
         Element requestHeadersElem = getFirstChildNodeByTagName(blacklistElem, "request-headers");
         if (requestHeadersElem != null) {
            for (Element blPath : getChildNodesByTagName(requestHeadersElem, "header")) {
               BlacklistRule blacklistRule = new BlacklistRule(blPath.getAttribute("name"), blPath.getAttribute("operator"));
               filterProps.getRequestHeaderBlacklistRules().add(blacklistRule);
            }
         }

         Element remoteIPElement = getFirstChildNodeByTagName(blacklistElem, "remoteip");
         if (remoteIPElement != null) {
            Element ipBlacklistCategory = getFirstChildNodeByTagName(remoteIPElement, "category");
            if (ipBlacklistCategory != null) {
               filterProps.blockTorIPAccess = "tor".equalsIgnoreCase(ipBlacklistCategory.getAttribute("value"));
            }
         }
      }
   }

   private static void initDefaultRequestHeaders(SecurityFilterProperties filterProps, Element root) {
      Element rElement = getFirstChildNodeByTagName(root, RuleSetParser.TagName.DEFAULT_REQUEST_HEADER_TAG.getValue());
      if (rElement != null) {
         initDefaultHeadersRule(rElement, filterProps);
      }
   }

   static void initDefaultHeadersRule(Element element, SecurityFilterProperties filterProps) {
      Element headersElement = getFirstChildNodeByTagName(element, "headers");
      if (headersElement != null) {
         for (Element headerElement : getChildNodesByTagName(headersElement, "header")) {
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
               filterProps.getDefaultRequestHeadersRuleWithRegexName().put(headerName, headerRule);
            } else {
               filterProps.getDefaultRequestHeadersRuleWithStrictName().put(headerName, headerRule);
               if (headerRule.getHeaderRule().isSecret()) {
                  filterProps.getDefaultSecretRequestHeaders().add(headerName);
               }
            }
         }

         Element cookiesElement = getFirstChildNodeByTagName(headersElement, "cookies");
         if (cookiesElement != null) {
            filterProps.setDefaultCookieRule(new CookieRequestHeaderRule(cookiesElement));
         }

         Element userAgentsElement = getFirstChildNodeByTagName(headersElement, "user-agent");
         if (userAgentsElement != null) {
            filterProps.setDefaultUserAgentRule(new UserAgentRequestHeaderRule(userAgentsElement));
         }
      }
   }

   private static void initExtraParamRule(SecurityFilterProperties filterProps, Element root) {
      List<Element> nodeList = getChildNodesByTagName(root, "extraparam");
      if (nodeList.size() > 0) {
         Node node = nodeList.get(0);
         if (node.getNodeType() == 1) {
            Element element = nodeList.get(0);
            ParameterRule rule = new ParameterRule(element);
            filterProps.addExtraParamRule(rule);
         }
      }
   }

   private static void initExtraJSONKeyRule(SecurityFilterProperties filterProps, Element root) {
      List<Element> nodeList = getChildNodesByTagName(root, "extrakey");
      if (nodeList.size() > 0) {
         Node node = nodeList.get(0);
         if (node.getNodeType() == 1) {
            Element element = nodeList.get(0);
            ParameterRule rule = new ParameterRule(element);
            filterProps.addExtraJSONKeyRule(rule);
         }
      }
   }

   private static void initURLRuleSet(SecurityFilterProperties filterProps, Element root, File file) {
      List<Element> urlNodelist = getChildNodesByTagName(root, RuleSetParser.TagName.URL.value);
      if (urlNodelist.size() > 0) {
         throw new RuntimeException("<url> element's should be enclosed with <urls> element in file :" + file.getName());
      } else {
         List<Element> urlsNodeList = getChildNodesByTagName(root, RuleSetParser.TagName.URLS.value);
         if (urlsNodeList != null) {
            for (int i = 0; i < urlsNodeList.size(); i++) {
               Node urlsNode = urlsNodeList.get(i);
               if (urlsNode.getNodeType() == 1) {
                  Element urlsElement = (Element)urlsNode;
                  ActionRule urlsActionRule = new ActionRule(filterProps, urlsElement);
                  List<Element> urlNodeList = getChildNodesByTagName(urlsElement, RuleSetParser.TagName.URL.value);
                  if (urlNodeList.size() != 0) {
                     String urls_prefix = ActionRule.getURLAttribute(urlsElement, "prefix");
                     if (SecurityUtil.isValid(urls_prefix)) {
                        urlsActionRule.setPrefix(urls_prefix);
                     }

                     for (int j = 0; j < urlNodeList.size(); j++) {
                        Node urlNode = urlNodeList.get(j);
                        if (urlNode.getNodeType() == 1) {
                           Element urlElement = (Element)urlNode;
                           filterProps.addURLRule(urlElement, urlsActionRule);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static void initJSONTemplateRule(SecurityFilterProperties filterProps, Element root, File file) {
      List<Element> jsonTemplateNodelist = getChildNodesByTagName(root, RuleSetParser.TagName.JSON_TEMPLATE.value);
      if (jsonTemplateNodelist.size() > 0) {
         throw new RuntimeException("<jsontemplate> element's should be enclosed with <jsontemplates> element in file :" + file.getName());
      } else {
         List<Element> jsonTemplatesNodeList = getChildNodesByTagName(root, RuleSetParser.TagName.JSON_TEMPLATES.value);
         if (jsonTemplatesNodeList != null) {
            for (int i = 0; i < jsonTemplatesNodeList.size(); i++) {
               Node jsonTemplatesNode = jsonTemplatesNodeList.get(i);
               if (jsonTemplatesNode.getNodeType() == 1) {
                  Element jsonTemplatesElement = (Element)jsonTemplatesNode;
                  JSONTemplateRule jsonTemplatesRule = new JSONTemplateRule(jsonTemplatesElement);
                  List<Element> jsonTemplateNodeList = getChildNodesByTagName(jsonTemplatesElement, RuleSetParser.TagName.JSON_TEMPLATE.value);
                  if (jsonTemplateNodeList != null) {
                     for (int j = 0; j < jsonTemplateNodeList.size(); j++) {
                        Node jsonTemplateNode = jsonTemplateNodeList.get(j);
                        if (jsonTemplateNode.getNodeType() == 1) {
                           Element jsonTemplateElement = (Element)jsonTemplateNode;
                           filterProps.addJSONTemplateRule(jsonTemplateElement, jsonTemplatesRule);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static void initParamGroups(SecurityFilterProperties filterProps, Element root) {
      for (Element paramGroupsElement : getChildNodesByTagName(root, RuleSetParser.TagName.PARAM_GROUPS.value)) {
         initParamGroups(filterProps, paramGroupsElement, RuleSetParser.TagName.PARAM_GROUP.value, RuleSetParser.TagName.PARAM.value);
      }
   }

   private static void initJSONKeyGroups(SecurityFilterProperties filterProps, Element root) {
      for (Element jsonKeyGroupsElement : getChildNodesByTagName(root, RuleSetParser.TagName.JSONKEY_GROUPS.value)) {
         initParamGroups(filterProps, jsonKeyGroupsElement, RuleSetParser.TagName.JSONKEY_GROUP.value, RuleSetParser.TagName.KEY.value);
      }
   }

   private static void initParamGroups(SecurityFilterProperties filterProps, Element paramGroupsElement, String paramGroupTagName, String paramTagName) {
      for (Element paramGroupElem : getChildNodesByTagName(paramGroupsElement, paramGroupTagName)) {
         List<Element> paramElemList = getChildNodesByTagName(paramGroupElem, paramTagName);
         List<ParameterRule> paramRules = null;
         if (paramElemList.size() > 0) {
            paramRules = new ArrayList<>();

            for (Element paramElem : paramElemList) {
               paramRules.add(new ParameterRule(paramElem));
            }
         }

         List<Element> criteriaElemList = getChildNodesByTagName(paramGroupElem, "or-criteria");
         List<OrCriteriaRule> orCriteriaRules = null;
         if (criteriaElemList.size() > 0) {
            orCriteriaRules = new ArrayList<>(criteriaElemList.size());
            paramRules = (List<ParameterRule>)(paramRules == null ? new ArrayList<>() : paramRules);

            for (Element criteriaElem : criteriaElemList) {
               OrCriteriaRule criteriaRule = null;

               try {
                  criteriaRule = new OrCriteriaRule(criteriaElem, paramTagName);
               } catch (RuntimeException var16) {
                  LOGGER.log(Level.SEVERE, "Error Msg : {0}, ParamGroup Name : {1}", new Object[]{var16.getMessage(), paramGroupElem.getAttribute("name")});
                  throw new IAMSecurityException("INVALID_CONFIGURATION");
               }

               orCriteriaRules.add(criteriaRule);

               for (ParameterRule paramRule : criteriaRule.getParameterRules()) {
                  paramRules.add(paramRule);
               }
            }
         }

         filterProps.addParamGroupRule(paramGroupElem.getAttribute("name"), paramRules, orCriteriaRules, paramTagName);
      }
   }

   private static void initTemplateRule(SecurityFilterProperties filterProps, Element root, File file) {
      List<Element> templateNodelist = getChildNodesByTagName(root, RuleSetParser.TagName.TEMPLATE.value);
      if (templateNodelist.size() > 0) {
         throw new RuntimeException("<template> element's should be enclosed with in <templates> element in file :" + file.getName());
      } else {
         List<Element> templatesNodeList = getChildNodesByTagName(root, RuleSetParser.TagName.TEMPLATES.value);
         if (!templatesNodeList.isEmpty()) {
            for (int i = 0; i < templatesNodeList.size(); i++) {
               Node templatesNode = templatesNodeList.get(i);
               if (templatesNode.getNodeType() == 1) {
                  Element templatesElement = (Element)templatesNode;
                  List<Element> templateNodeList = getChildNodesByTagName(templatesElement, RuleSetParser.TagName.TEMPLATE.value);

                  for (int j = 0; j < templateNodeList.size(); j++) {
                     Node templateNode = templateNodeList.get(j);
                     if (templateNode.getNodeType() == 1) {
                        Element templateElement = (Element)templateNode;
                        filterProps.addTemplateRule(templateElement);
                     }
                  }
               }
            }
         }
      }
   }

   private static void initRegexPattern(SecurityFilterProperties filterProps, Element root, String fileName) {
      NodeList nodelist = root.getElementsByTagName("regex");
      List<RegexRule> regexRules = new ArrayList<>();

      for (int i = 0; i < nodelist.getLength(); i++) {
         Node node = nodelist.item(i);
         if (node.getNodeType() == 1) {
            Element element = (Element)nodelist.item(i);
            regexRules.add(new RegexRule(element));
         }
      }

      filterProps.addRegularExpressions(regexRules, fileName);
   }

   private static void initProperties(SecurityFilterProperties filterProps, Element root) throws Exception {
      NodeList nodelist = root.getElementsByTagName("property");
      Properties props = new Properties();

      for (int i = 0; i < nodelist.getLength(); i++) {
         Node node = nodelist.item(i);
         if (node.getNodeType() == 1) {
            Element element = (Element)nodelist.item(i);
            String name = element.getAttribute("name");
            String value = element.getAttribute("value");
            props.setProperty(name, value);
         }
      }

      filterProps.addProperties(props);
      filterProps.initSecurityProperties();
   }

   private static void initContentTypes(SecurityFilterProperties filterProps, Element root) {
      NodeList nodelist = root.getElementsByTagName("content-type");
      Properties props = new Properties();
      Properties xssProps = new Properties();

      for (int i = 0; i < nodelist.getLength(); i++) {
         Node node = nodelist.item(i);
         if (node.getNodeType() == 1) {
            Element element = (Element)nodelist.item(i);
            String name = element.getAttribute("name");
            String value = element.getAttribute("content-types");
            if (SecurityUtil.isValid(value)) {
               String xssPatternName = element.getAttribute("xss");
               if (props.containsKey(name)) {
                  throw new RuntimeException("Duplicate content-type found. The content-type rule: '" + name + "' is already defined");
               }

               props.setProperty(name, value);
               if (!"".equals(xssPatternName)) {
                  xssProps.setProperty(name, xssPatternName);
               }
            }
         }
      }

      filterProps.addContentTypes(props);
      filterProps.addContentTypesXSS(xssProps);
   }

   private static void initContentTypesRule(SecurityFilterProperties filterProps, Element securityElement, File securityXMLFile) {
      for (Element contentTypesElement : getChildNodesByTagName(securityElement, "content-types")) {
         for (Element contentTypeElement : getChildNodesByTagName(contentTypesElement, "content-type")) {
            try {
               if (SecurityUtil.isValid(contentTypeElement.getAttribute("extends")) || contentTypeElement.getChildNodes().getLength() > 0) {
                  ContentTypeRule contentTypeRule = new ContentTypeRule(contentTypeElement);
                  filterProps.addContentTypeRule(contentTypeRule);
               }
            } catch (Exception var8) {
               LOGGER.log(Level.SEVERE, "Invalid configuration at the file: {0}", new Object[]{securityXMLFile.getName()});
               throw var8;
            }
         }
      }
   }

   private static void initDefaultParams(SecurityFilterProperties filterProps, Element root, File file) {
      NodeList nodelist = root.getElementsByTagName("defaultparams");

      for (int i = 0; i < nodelist.getLength(); i++) {
         Node node = nodelist.item(i);
         if (node.getNodeType() == 1) {
            Element element = (Element)node;
            if ("true".equalsIgnoreCase(element.getAttribute("allow-override"))) {
               initOverrideAllowedDefaultParams(filterProps, element, file);
            } else {
               NodeList paramsList = node.getChildNodes();

               for (int j = 0; j < paramsList.getLength(); j++) {
                  if (paramsList.item(j).getNodeType() == 1) {
                     Element ele = (Element)paramsList.item(j);
                     ParameterRule rule = new ParameterRule(ele);
                     SecurityRequestWrapper.addDefaultParameter(rule.getParamName(), rule);
                  }
               }
            }
         }
      }
   }

   private static void initOverrideAllowedDefaultParams(SecurityFilterProperties filterProps, Element element, File file) {
      for (Element paramElem : getChildNodesByTagName(element, RuleSetParser.TagName.PARAM.value)) {
         ParameterRule rule = new ParameterRule(paramElem);
         if (rule.isParamNameInRegex()) {
            throw new RuntimeException(
               "Invalid Configuration :: Param name regex is not supported for the param : "
                  + rule.getParamName()
                  + " configured under defaultparams in security xml file : "
                  + file.getName()
            );
         }

         filterProps.addOverrideAllowedDefaultParameter(rule.getParamName(), rule);
      }
   }

   private static void initProxyURLs(SecurityFilterProperties filterProps, Element root) {
      NodeList nodelist = root.getElementsByTagName("proxy");

      for (int i = 0; i < nodelist.getLength(); i++) {
         Node node = nodelist.item(i);
         if (node.getNodeType() == 1) {
            Element element = (Element)nodelist.item(i);
            filterProps.addProxyURL(element);
         }
      }
   }

   private static void initProxyPolicies(SecurityFilterProperties filterProps, Element root, String fileName) {
      List<Element> proxyPolicies = getChildNodesByTagName(root, RuleSetParser.TagName.PROXY_POLICY.value);
      int size = proxyPolicies.size();
      if (size <= 1 && (size != 1 || filterProps.allowedServicesViaProxy == null)) {
         if (size == 1) {
            filterProps.addProxyPolicy(proxyPolicies.get(0).getAttribute("allowed-services"));
         }
      } else {
         LOGGER.log(Level.SEVERE, "More than one global <proxy-policy> rules are not allowed . Duplicate global <proxy-policy> found in file : {0}", fileName);
         throw new IAMSecurityException(
            "More than one global <proxy-policy> rules are not allowed. Duplicate global <proxy-policy> found in file : " + fileName
         );
      }
   }

   private static void initPiiDetectorRule(SecurityFilterProperties filterProps, Element root, File file) {
      if (getChildNodesByTagName(root, RuleSetParser.TagName.PIIDETECTOR.value).size() > 1) {
         throw new RuntimeException("More then one <pii-detector> element in file :" + file.getName());
      } else {
         Element detector = getFirstChildNodeByTagName(root, RuleSetParser.TagName.PIIDETECTOR.value);
         if (detector != null && detector.getAttributes() != null) {
            Element classifier = getFirstChildNodeByTagName(detector, RuleSetParser.TagName.PIICLASSIFIER.value);
            if (classifier != null && classifier.getChildNodes() != null) {
               filterProps.setPIIDetectorRule(classifier);
            }
         }
      }
   }

   private static void initExceptionsRule(SecurityFilterProperties securityFilterProperties, Element securityElement, File securityXMLFile) {
      List<Element> exceptionsElems = getChildNodesByTagName(securityElement, "exceptions");
      if (!exceptionsElems.isEmpty()) {
         for (Element exceptionsElem : exceptionsElems) {
            for (Element exceptionElem : getChildNodesByTagName(exceptionsElem, "exception")) {
               securityFilterProperties.addExceptionRule(new ExceptionRule(exceptionElem));
            }
         }
      }
   }

   private static void initMetaDataRemovalPolicy(SecurityFilterProperties filterProps, Element root) {
      NodeList metadataRemovalList = root.getElementsByTagName("metadata-removal-policy");

      for (int i = 0; i < metadataRemovalList.getLength(); i++) {
         Node metadataRemoval = metadataRemovalList.item(i);
         if (metadataRemoval.getNodeType() == 1) {
            Element element = (Element)metadataRemoval;
            MetadataRemovalPolicy metadataRemovalPolicy = new MetadataRemovalPolicy(element);
            filterProps.addMetadataRemovalPolicy(metadataRemovalPolicy);
         }
      }
   }

   private static Document parseXmlFile(File file) throws Exception {
      Document document = null;
      return SecurityUtil.getDocumentBuilder().parse(file);
   }

   public static List<Element> getChildNodesByTagName(Element element, String tagName) {
      List<Element> nodeList = new ArrayList<>();

      for (Node childNode = element.getFirstChild(); childNode != null; childNode = childNode.getNextSibling()) {
         if (childNode.getNodeType() == 1 && childNode.getNodeName().equalsIgnoreCase(tagName)) {
            Element childElement = (Element)childNode;
            nodeList.add(childElement);
         }
      }

      return nodeList;
   }

   public static List<Element> getUniqueChildNodes(Element element) {
      List<Element> nodeList = new ArrayList<>();
      List<String> eleNameList = new ArrayList<>();

      for (Node childNode = element.getFirstChild(); childNode != null; childNode = childNode.getNextSibling()) {
         String nodeName = StringUtil.toLowerCase(childNode.getNodeName());
         if (childNode.getNodeType() == 1 && !eleNameList.contains(nodeName)) {
            Element childElement = (Element)childNode;
            nodeList.add(childElement);
            eleNameList.add(nodeName);
         }
      }

      return nodeList;
   }

   public static Element getFirstChildNodeByTagName(Element element, String tagName) {
      for (Node childNode = element.getFirstChild(); childNode != null; childNode = childNode.getNextSibling()) {
         if (childNode.getNodeType() == 1 && childNode.getNodeName().equalsIgnoreCase(tagName)) {
            return (Element)childNode;
         }
      }

      return null;
   }

   private static void parseXssPattern(SecurityFilterProperties filterProps, Element root) {
      NodeList nl = root.getElementsByTagName("xsspatterns");
      if (nl != null && nl.getLength() > 0) {
         Element regexset = (Element)nl.item(0);
         NodeList children = regexset.getElementsByTagName("xsspattern");

         for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child.getNodeType() == 1) {
               Element e = (Element)child;
               String name = e.getAttribute("name");
               XSSUtil xssUtil = new XSSUtil(SecurityUtil.getElementProperties(e));
               filterProps.addXSSUtil(name, xssUtil);
            }
         }
      }
   }

   public static void validateXMLConfiguration(SecurityFilterProperties sfp, Collection<URLRule> allURLRule) {
      List<String> errorMessages = new ArrayList<>();

      for (URLRule rule : allURLRule) {
         String result = rule.validateConfiguration(sfp);
         if (result != null) {
            errorMessages.add(result);
         }
      }

      ParameterRule extraParamRule = sfp.getExtraParamRule();
      if (extraParamRule != null) {
         if (sfp.isIgnoreExtraParam()) {
            errorMessages.add("Extra parameter configuration error : Either extraparameter rule or ignore.extra.param property should be specified");
         } else {
            String result = extraParamRule.validateConfiguration(sfp);
            if (result != null) {
               errorMessages.add("Extra parameter configuration error : " + result);
            }
         }
      }

      Collection<XSSUtil> xssUtils = sfp.getXSSUtils();
      if (xssUtils != null) {
         for (XSSUtil xssUtil : xssUtils) {
            if (xssUtil.getExtendsFilter() != null && !xssUtil.isFilterExtended()) {
               errorMessages.add(
                  "XSS Pattern extends configuration error : "
                     + xssUtil.getName()
                     + " Check if extended xsspattern  : "
                     + xssUtil.getExtendsFilter()
                     + " exists (or) if the extended xsspattern already extends another xsspattern (Currently only one level of xsspattern inheritance supported.)"
               );
            }
         }
      }

      if (errorMessages.size() > 0) {
         LOGGER.log(Level.SEVERE, convertToString(errorMessages));
         throw new RuntimeException("Invalid security configuration");
      }
   }

   static String convertToString(List<String> messages) {
      String str = "\n\n******************************************\n\nSECURITY.XML VALIDATION FAILED :\n\n******************************************\n";

      for (String message : messages) {
         str = str + "\n" + message;
      }

      return str;
   }

   public static enum TagName {
      URLS("urls"),
      URL("url"),
      PARAM("param"),
      JSON_TEMPLATES("jsontemplates"),
      JSON_TEMPLATE("jsontemplate"),
      KEY("key"),
      VALUE("value"),
      PARAM_GROUPS("param-groups"),
      PARAM_GROUP("param-group"),
      JSONKEY_GROUPS("jsonkey-groups"),
      JSONKEY_GROUP("jsonkey-group"),
      TEMPLATE("template"),
      TEMPLATES("templates"),
      URL_VALIDATOR("url-validator"),
      URL_VALIDATORS("url-validators"),
      SCHEME("scheme"),
      CUSTOM_SCHEME("custom-scheme"),
      DOMAIN_AUTHORITY("domainauthority"),
      PATHINFO("pathinfo"),
      QUERYSTRING("querystring"),
      FRAGMENT("fragment"),
      DATAPART("datapart"),
      MIMETYPES("mimetypes"),
      CHARSETS("charsets"),
      ENCODING("encoding"),
      DEFAULT_REQUEST_HEADER_TAG("default-request-headers"),
      PROXY_POLICY("proxy-policy"),
      XML_SCHEMA("xml-schema"),
      CACHE_CONFIGURATIONS("cache-configurations"),
      CACHE_CONFIGURATION("cache-configuration"),
      INTERNAL_REQUEST_HEADER_TAG("internal-request-headers"),
      ZIP_SANITIZER("zip-sanitizer"),
      ZIP_SANITIZERS("zip-sanitizers"),
      PIIDETECTOR("pii-detector"),
      PIICLASSIFIER("pii-classifier"),
      PARAM_OR_STREAM("paramorstream"),
      BLACKLIST_RULES("blacklist-rules");

      private String value;

      private TagName(String value) {
         this.value = value;
      }

      public String getValue() {
         return this.value;
      }
   }
}
