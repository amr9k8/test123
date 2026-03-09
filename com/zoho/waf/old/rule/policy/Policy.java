package com.zoho.waf.old.rule.policy;

import com.zoho.waf.old.Mode;
import com.zoho.waf.old.rule.COMPONENT;
import com.zoho.waf.old.rule.CONFIG;
import com.zoho.waf.old.rule.Configuration;
import com.zoho.waf.old.rule.Rule;
import com.zoho.waf.old.rule.RuleException;
import com.zoho.waf.util.MapAndSet;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.XMLUtil;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class Policy extends Rule {
   private static final Logger LOGGER = Logger.getLogger(Policy.class.getName());
   private Map<String, String> configurationmapping = new HashMap<>();
   private Map<String, Configuration> configuration = new HashMap<>();
   private Map<Policy.POLICY_TYPE, Map<String, Policy>> policyMap = new HashMap<>();
   private Map<Policy.POLICY_TYPE, List<String>> policyReference = new HashMap<>();
   private Rule rule;
   private Policy.POLICY_TYPE policyType;
   private Mode validationMode;
   private Map<Policy.POLICY_TYPE, Map<COMPONENT, MapAndSet>> flattenedMap = null;

   public Policy(Rule parent, Element element, Policy.POLICY_TYPE type) {
      super(parent, element);
      this.policyType = type;
   }

   public Policy(Rule parent, String learnedPolicyName, Policy.POLICY_TYPE type) {
      super(parent, null);
      this.name = learnedPolicyName;
      this.policyType = type;
   }

   public void init(Element root) throws RuleException, WAFPolicyException {
      this.initAttributes(root);
      NodeList children = root.getChildNodes();

      for (int i = 0; i < children.getLength(); i++) {
         Node node = children.item(i);
         if (1 == node.getNodeType()) {
            Element element = (Element)node;
            this.initComponent(element);
         }
      }
   }

   public void initAttributes(Element element) {
   }

   public void initComponent(Element element) throws RuleException, WAFPolicyException {
      String childTagName = element.getTagName();
      COMPONENT component = CONFIG.POLICY.getComponent(childTagName);
      if (component != null) {
         switch (component) {
            case configurationmapping:
               this.initConfigurationMapping(element);
               break;
            case configurations:
               this.initConfigurations(element);
               break;
            case policies:
               this.initPolicies(element);
               break;
            default:
               Rule rule = Rule.getRule(this, element);
               Policy.POLICY_TYPE policyType = Policy.POLICY_TYPE.getValueOf(element.getNodeName());
               if (policyType != null && rule.getPolicyReference() != null) {
                  this.addPolicyReference(policyType, rule.getPolicyReference());
               } else {
                  this.rule = rule;
               }
         }
      }
   }

   public void addPolicyReference(Policy.POLICY_TYPE type, String reference) {
      if (!this.policyReference.containsKey(type)) {
         this.policyReference.put(type, new ArrayList<>());
      }

      this.policyReference.get(type).add(reference);
   }

   private void initConfigurationMapping(Element root) throws RuleException, WAFPolicyException {
      for (Element element : XMLUtil.getChildElementsByTagName(root, "configuration")) {
         String name = XMLUtil.getAttribute(element, "name");
         String mappedAttributeName = XMLUtil.getAttribute(element, "attribute-name");
         if (!this.configurationmapping.containsKey(name)) {
            this.configurationmapping.put(name, mappedAttributeName);
         }
      }
   }

   public void initConfigurations(Element root) throws RuleException, WAFPolicyException {
      for (Element element : XMLUtil.getChildElementsByTagName(root, "configuration")) {
         this.initConfiguration(element);
      }
   }

   public void initConfiguration(Element element) throws RuleException, WAFPolicyException {
      String name = XMLUtil.getAttribute(element, "name");
      if (name == null) {
         throw new WAFPolicyException(WAFPolicyErrorCode.ERROR_POLICY_CONFIGURATION_NAME_IS_NULL);
      } else {
         Configuration configuration = new Configuration(name, element);
         if (this.configuration.containsKey(name)) {
            LOGGER.log(Level.SEVERE, "Configuration name : {0} is already exists", name);
            throw new WAFPolicyException(WAFPolicyErrorCode.ERROR_POLICY_CONFIGURATION_IS_ALREADY_FOUND, new Object[]{name});
         } else {
            this.configuration.put(name, configuration);
         }
      }
   }

   public void initPolicies(Element policiesElement) throws RuleException, WAFPolicyException {
      NodeList list = policiesElement.getChildNodes();

      for (int i = 0; i < list.getLength(); i++) {
         Node node = list.item(i);
         if (node.getNodeType() == 1) {
            Element policyElement = (Element)node;
            this.initPolicy(policyElement);
         }
      }
   }

   public void initPolicy(Element templateElement) throws RuleException, WAFPolicyException {
      Policy.POLICY_TYPE type = WAFPolicyFactory.getPolicyType(StringUtil.toLowerCase(templateElement.getNodeName()));
      Policy policy = WAFPolicyFactory.getPolicy(this, type, templateElement);
      policy.init(templateElement);
      this.addPolicy(type, policy);
   }

   public void addPolicy(Policy.POLICY_TYPE type, Policy policy) throws WAFPolicyException {
      String name = policy.getName();
      Map<String, Policy> policyInnerMap = this.policyMap.get(type);
      if (policyInnerMap == null) {
         policyInnerMap = new HashMap<>();
         this.policyMap.put(type, policyInnerMap);
      }

      if (!policyInnerMap.containsKey(name)) {
         policyInnerMap.put(name, policy);
      } else {
         LOGGER.log(Level.SEVERE, "Policy name : {0} is already exists", name);
         throw new WAFPolicyException(WAFPolicyErrorCode.ERROR_POLICY_NAME_IS_ALREADY_FOUND);
      }
   }

   @Override
   public Mode getValidationMode() {
      if (this.validationMode == null) {
         Configuration modeObj = this.configuration.get("validation.mode");
         if (modeObj != null) {
            this.validationMode = Mode.valueOf(modeObj.getValue().toString());
         }

         if (this.validationMode != null) {
            return this.validationMode;
         }

         Rule parent = this.getParent();
         if (parent != null) {
            if (parent instanceof Policy) {
               Policy parentPolicy = (Policy)parent;
               return parentPolicy.getValidationMode();
            }

            LOGGER.log(Level.SEVERE, "CAUTION : ValidationMode Get - The parent policy is not instance of policy {0} ", new Object[]{parent.toJSON()});
         }
      }

      return this.validationMode;
   }

   @Override
   public boolean isLearningModeEnabled() {
      return Mode.learning.equals(this.getValidationMode());
   }

   public String getConfigurationValue(String configName) {
      if (this.configuration.containsKey(configName)) {
         return (String)this.configuration.get(configName).getValue();
      } else {
         Rule parent = this.getParent();
         if (parent != null) {
            if (parent instanceof Policy) {
               Policy parentPolicy = (Policy)parent;
               return parentPolicy.getConfigurationValue(configName);
            }

            LOGGER.log(Level.SEVERE, "CAUTION :Configuration Get - The parent policy is not instance of policy {0}   ", new Object[]{parent.toJSON()});
         }

         return null;
      }
   }

   @Override
   public JSONObject toJSON() {
      JSONObject object = super.toJSON();
      if (this.configurationmapping.size() > 0) {
         JSONObject configMapping = new JSONObject();

         for (Entry<String, String> entry : this.configurationmapping.entrySet()) {
            configMapping.put(entry.getKey(), entry.getValue());
         }

         object.put("CONFIG_MAPPING", configMapping);
      }

      if (this.configuration.size() > 0) {
         JSONObject configurationObj = new JSONObject();

         for (Entry<String, Configuration> entry : this.configuration.entrySet()) {
            configurationObj.put(entry.getKey(), entry.getValue().toJSON());
         }

         if (configurationObj.length() > 0) {
            object.put("CONFIGURATION", configurationObj);
         }
      }

      if (this.policyMap.size() > 0) {
         JSONObject policyObject = new JSONObject();

         for (Entry<Policy.POLICY_TYPE, Map<String, Policy>> entry : this.policyMap.entrySet()) {
            String ptype = entry.getKey().name();
            Map<String, Policy> policies = entry.getValue();
            JSONObject childPoliciesObj = new JSONObject();

            for (Entry<String, Policy> cpolicyEntry : policies.entrySet()) {
               childPoliciesObj.put(cpolicyEntry.getKey(), cpolicyEntry.getValue().toJSON());
            }

            policyObject.put(ptype, childPoliciesObj);
         }

         object.put("POLICIES", policyObject);
      }

      if (this.policyReference.size() > 0) {
         JSONObject policyReferenceObj = new JSONObject();

         for (Entry<Policy.POLICY_TYPE, List<String>> entry : this.policyReference.entrySet()) {
            List<String> values = entry.getValue();
            JSONArray refValueArray = new JSONArray();

            for (String val : values) {
               refValueArray.put(val);
            }

            policyReferenceObj.put(entry.getKey().name(), refValueArray);
         }

         object.put("POLICIES_REF", policyReferenceObj);
      }

      if (this.rule != null) {
         object.put("RULE", this.rule.toJSON());
      }

      return object;
   }

   @Override
   public Element toXML(Element parent, Document doc) {
      Element parentEle = super.toXML(parent, doc);
      if (this.configuration.size() > 0) {
         Element property_ele = doc.createElement("configurations");

         for (Configuration configInst : this.configuration.values()) {
            configInst.toXML(property_ele, doc);
         }

         parentEle.appendChild(property_ele);
      }

      if (this.rule != null) {
         Element htmlrule = doc.createElement(StringUtil.toLowerCase(this.policyType.name()));
         this.rule.toXML(htmlrule, doc);
         htmlrule.removeAttribute("primary-key");
         parentEle.appendChild(htmlrule);
      }

      if (this.policyReference.size() > 0) {
         for (List<String> policyRefVal : this.policyReference.values()) {
            for (String val : policyRefVal) {
               Element refPolicy = doc.createElement(StringUtil.toLowerCase(this.policyType.name()));
               refPolicy.setAttribute("policy", val);
               parentEle.appendChild(refPolicy);
            }
         }
      }

      if (this.policyMap.size() > 0) {
         Element policy_ele = doc.createElement("policies");

         for (Entry<Policy.POLICY_TYPE, Map<String, Policy>> entry : this.policyMap.entrySet()) {
            Policy.POLICY_TYPE ptype = entry.getKey();
            List<String> policyRefName = this.policyReference.get(entry.getKey());
            Map<String, Policy> policies = entry.getValue();

            for (Entry<String, Policy> cpolicyEntry : policies.entrySet()) {
               if (policyRefName != null) {
                  if (!policyRefName.contains(cpolicyEntry.getKey())) {
                     this.appendPolicy(policy_ele, ptype, doc, cpolicyEntry.getValue());
                  }
               } else {
                  this.appendPolicy(policy_ele, ptype, doc, cpolicyEntry.getValue());
               }
            }
         }

         parentEle.appendChild(policy_ele);
      }

      return parent;
   }

   public Element appendPolicy(Element policy_ele, Policy.POLICY_TYPE ptype, Document doc, Policy cpolicyEntryValue) {
      String policy_ele_name = WAFPolicyFactory.getPolicyTag(ptype);
      Element grandParent_ele = doc.createElement(policy_ele_name);
      cpolicyEntryValue.toXML(grandParent_ele, doc);
      policy_ele.appendChild(grandParent_ele);
      return policy_ele;
   }

   public void handleReferredPolicies() throws WAFPolicyException {
      if (this.policyMap.size() > 0) {
         for (Map<String, Policy> entry : this.policyMap.values()) {
            for (Policy policy : entry.values()) {
               policy.handleReferredPolicies();
            }
         }
      }

      for (Entry<Policy.POLICY_TYPE, List<String>> entry : this.policyReference.entrySet()) {
         for (String policyName : entry.getValue()) {
            Policy policy = this.getPolicy(entry.getKey(), policyName);
            if (policy != null) {
               this.addPolicy(entry.getKey(), policy);
            }
         }
      }
   }

   public Policy getPolicy(Policy.POLICY_TYPE policyType, String policyName) {
      for (Rule parentRule = this; parentRule != null && parentRule instanceof Policy; parentRule = parentRule.getParent()) {
         Policy parentPolicy = (Policy)parentRule;
         Policy innerPolicy = parentPolicy.getPolicyByName(policyType, policyName);
         if (innerPolicy != null) {
            return innerPolicy;
         }
      }

      return null;
   }

   public boolean containsPolicy(Policy.POLICY_TYPE policyType, String policyName) {
      Map<String, Policy> innerPolicy = this.policyMap.get(policyType);
      return innerPolicy != null && innerPolicy.containsKey(policyName);
   }

   public Policy getPolicyByName(Policy.POLICY_TYPE policyType, String policyName) {
      Map<String, Policy> innerPolicy = this.policyMap.get(policyType);
      return innerPolicy != null && innerPolicy.containsKey(policyName) ? innerPolicy.get(policyName) : null;
   }

   public Collection<Policy> getPolicyByType(Policy.POLICY_TYPE policyType) {
      Map<String, Policy> innerPolicy = this.policyMap.get(policyType);
      return innerPolicy != null ? innerPolicy.values() : null;
   }

   public Map<String, Configuration> getConfiguration() {
      return this.configuration;
   }

   public void setConfiguration(Map<String, Configuration> configuration) {
      this.configuration = configuration;
   }

   public void setConfiguration(Configuration config) {
      if (!this.configuration.containsKey(config.getName())) {
         this.configuration.put(config.getName(), config);
      }
   }

   public Rule getRule() {
      return this.rule;
   }

   public void setRule(Rule rule) {
      this.rule = rule;
   }

   public void resetFlattenedMap() {
      Map<Policy.POLICY_TYPE, Map<COMPONENT, MapAndSet>> flattenedMap = this.getRootFlattenedMap();
      if (flattenedMap != null) {
         new HashMap();
      }
   }

   public Map<Policy.POLICY_TYPE, Map<COMPONENT, MapAndSet>> getRootFlattenedMap() {
      if (this.flattenedMap != null) {
         return this.flattenedMap;
      } else {
         Rule parent = this.getParent();
         if (parent != null && parent instanceof Policy) {
            Policy parentPolicy = (Policy)parent;
            return parentPolicy.getRootFlattenedMap();
         } else {
            return this.flattenedMap;
         }
      }
   }

   protected void initFlattenedMap() {
      this.flattenedMap = new HashMap<>();
   }

   public Policy.POLICY_TYPE getPolicyType() {
      return this.policyType;
   }

   public static enum POLICY_TYPE {
      REGEXP,
      JSONOBJECT,
      JSONARRAY,
      ROOT;

      public static Policy.POLICY_TYPE getValueOf(String nodeName) {
         try {
            return valueOf(StringUtil.toUpperCase(nodeName));
         } catch (Exception var2) {
            return null;
         }
      }

      // $VF: synthetic method
      private static Policy.POLICY_TYPE[] $values() {
         return new Policy.POLICY_TYPE[]{REGEXP, JSONOBJECT, JSONARRAY, ROOT};
      }
   }
}
