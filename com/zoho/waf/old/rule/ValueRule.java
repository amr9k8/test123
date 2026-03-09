package com.zoho.waf.old.rule;

import com.zoho.waf.old.TYPE;
import com.zoho.waf.old.util.CommonUtil;
import com.zoho.waf.util.SafeContentCheckerUtil;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.XMLUtil;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class ValueRule extends Rule {
   private static final Logger LOGGER = Logger.getLogger(ValueRule.class.getName());
   private static final Set<VoidValueType> DEFAULT_VOID_VALUE_TYPE_LIST = Collections.unmodifiableSet(
      new HashSet<>(Arrays.asList(VoidValueType.JSON_VOID_VALUE_TYPE.EMPTY_ARRAY, VoidValueType.JSON_VOID_VALUE_TYPE.EMPTY_OBJECT))
   );
   private static final String VOID_VALUE_LIST = "void.value.list";
   private static final String ALLOW_VOID = "allow.void";
   private long minLength = -1L;
   private long maxLength = -1L;
   private Set<VoidValueType> voidValueTypeList;
   private Boolean allowVoid;
   private static int valueLimit = 10;
   private boolean ready = false;
   private String value;
   private List<String> valueList = null;
   private OPERATOR operator;

   public ValueRule(Rule parent, Element element) {
      super(parent, element);
      String minLenStr = XMLUtil.getAttribute(element, "min-len");
      if (minLenStr != null) {
         this.minLength = Long.parseLong(minLenStr);
      }

      String maxLenStr = XMLUtil.getAttribute(element, "max-len");
      if (maxLenStr != null) {
         this.maxLength = Long.parseLong(maxLenStr);
      }

      this.value = XMLUtil.getAttribute(element, "value");
      Element literalList = XMLUtil.getFirstChildElementByTagName(element, "literal-list");
      if (literalList != null) {
         this.valueList = new CopyOnWriteArrayList<>();

         for (Element regexEle : XMLUtil.getChildElementsByTagName(literalList, "literal")) {
            String value = XMLUtil.getAttribute(regexEle, "value");
            if (CommonUtil.isValid(value)) {
               this.valueList.add(value);
            }
         }
      }

      String operatorStr = XMLUtil.getAttribute(element, "operator");
      if (operatorStr != null) {
         this.operator = OPERATOR.valueOf(StringUtil.toUpperCase(operatorStr));
      }

      this.voidValueTypeList = this.computeVoidValueList(Configuration.getConfigurationValue(element, "void.value.list"));
      String allowVoid = Configuration.getConfigurationValue(element, "allow.void");
      if (CommonUtil.isValid(allowVoid)) {
         this.allowVoid = allowVoid.equalsIgnoreCase("true");
      }
   }

   public ValueRule(Rule parent, String name, Object value, TYPE type) {
      super(parent, name, type);
      if (CommonUtil.isValid(value)) {
         String valueStr = value.toString();
         if (TYPE.isPrimitiveType(type) && valueStr.indexOf(",") != -1) {
            this.updateValueListBySplit(valueStr);
            this.setPreSplit(",");
         } else {
            this.value = valueStr;
         }
      }
   }

   private void updateValueListBySplit(String valueStr) {
      if (this.valueList == null) {
         this.valueList = new CopyOnWriteArrayList<>();
      }

      String[] literalList = valueStr.split(",");

      for (String literal : literalList) {
         if (CommonUtil.isValid(literal) && !this.valueList.contains(literal)) {
            this.valueList.add(literal);
         }
      }
   }

   private Set<VoidValueType> computeVoidValueList(String invalidValueList) {
      Set<VoidValueType> invalidValueTypeList = null;
      if (CommonUtil.isValid(invalidValueList)) {
         invalidValueTypeList = new HashSet<>();
         String[] jsonInvalids = invalidValueList.split(",");

         for (String jsonInvalid : jsonInvalids) {
            jsonInvalid = jsonInvalid.trim();
            VoidValueType invalidValueType = VoidValueType.getVoidValueType(jsonInvalid);
            if (invalidValueType != null) {
               if (invalidValueTypeList.contains(invalidValueType)) {
                  LOGGER.log(Level.SEVERE, "The given \"{0}\" invalid type is been already included", jsonInvalid);
               } else {
                  invalidValueTypeList.add(invalidValueType);
               }
            } else {
               LOGGER.log(
                  Level.SEVERE,
                  "The given \"{0}\" invalid type is invalid and it must be one from the following list \"{1}\"",
                  new Object[]{jsonInvalid, VoidValueType.CONFIG_TO_ENUM.keySet()}
               );
            }
         }
      }

      return invalidValueTypeList;
   }

   public void addVoidValueType(VoidValueType invalidValueType) {
      this.getVoidValueTypeList().add(invalidValueType);
   }

   public Set<VoidValueType> getVoidValueTypeList() {
      if (this.voidValueTypeList == null) {
         this.voidValueTypeList = this.computeVoidValueList(this.getPolicy().getConfigurationValue("void.value.list"));
         if (this.voidValueTypeList == null) {
            this.voidValueTypeList = new HashSet<>(DEFAULT_VOID_VALUE_TYPE_LIST);
         }
      }

      return this.voidValueTypeList;
   }

   public void setAllowVoid(boolean allowVoid) {
      this.allowVoid = allowVoid;
   }

   public boolean isAllowVoid() {
      if (this.allowVoid == null) {
         String allowVoid = this.getPolicy().getConfigurationValue("allow.void");
         if (allowVoid != null) {
            this.allowVoid = allowVoid.equalsIgnoreCase("true");
         } else {
            this.allowVoid = true;
         }
      }

      return this.allowVoid;
   }

   public long getMinLength() {
      return this.minLength;
   }

   public long getMaxLength() {
      if (this.maxLength == -1L) {
         String maxLen = this.getPolicy().getConfigurationValue("input.max.length");
         if (CommonUtil.isValid(maxLen)) {
            this.maxLength = Integer.parseInt(maxLen);
         }
      }

      return this.maxLength;
   }

   public void setMaxLength(int length) {
      this.maxLength = length;
   }

   public String getValue() {
      return this.value;
   }

   public OPERATOR getOperator() {
      return this.operator;
   }

   public List<String> getValueList() {
      return this.valueList;
   }

   public List<String> getValueListOrValue() {
      if (this.valueList == null && this.value != null) {
         List<String> list = new CopyOnWriteArrayList<>();
         list.add(this.value);
         return list;
      } else {
         return this.valueList;
      }
   }

   public void resetValueList() {
      if (this.valueList != null && this.valueList.size() > 0) {
         this.valueList.clear();
      }
   }

   public void addValue(String value) {
      value = SafeContentCheckerUtil.getSafeString(value);
      if (CommonUtil.isValid(value)) {
         String valueStr = value.toString();
         if (this.typeObject != null && TYPE.isPrimitiveType(this.typeObject) && valueStr.indexOf(",") != -1) {
            this.updateValueListBySplit(valueStr);
         } else {
            if (this.valueList == null) {
               this.valueList = new CopyOnWriteArrayList<>();
               String oldValue = this.getValue();
               if (oldValue != null) {
                  this.valueList.add(oldValue);
                  if (oldValue.equals(value)) {
                     return;
                  }
               }
            }

            if (!this.valueList.contains(value)) {
               this.valueList.add(value);
            }
         }
      }
   }

   private boolean isLimitReached() {
      this.setRelearnThreshold();
      return this.valueList != null && this.valueList.size() >= valueLimit;
   }

   private void setRelearnThreshold() {
      String relearnThreshold = this.getPolicy().getConfigurationValue("learning.relearn.threshold");
      if (CommonUtil.isValid(relearnThreshold)) {
         valueLimit = Integer.parseInt(relearnThreshold);
      }
   }

   public boolean isReady() {
      return this.ready;
   }

   public void addAndAllowVoidValueType(VoidValueType invalidValueType) {
      this.addVoidValueType(invalidValueType);
      this.setAllowVoid(true);
   }

   @Override
   public void create() {
      List<String> list = this.getValueListOrValue();
      if (list != null) {
         super.create();
         this.voidValueTypeList = new HashSet<>();
         this.allowVoid = null;

         for (String value : list) {
            int length = value.length();
            if (length == 0) {
               this.addVoidValueType(VoidValueType.VOID_VALUE_TYPE.EMPTY_VALUE);
            }

            if (this.maxLength == -1L || this.maxLength < length) {
               this.maxLength = length;
            }

            if ("null".equals(value)) {
               this.addVoidValueType(VoidValueType.VOID_VALUE_TYPE.NULL_VALUE);
            }
         }
      }
   }

   @Override
   public boolean update(Object value) {
      if (!this.ready) {
         this.addValue(value.toString());
         if (this.isLimitReached()) {
            this.create();
         }
      }

      int length = value.toString().length();
      if (length == 0) {
         this.addVoidValueType(VoidValueType.VOID_VALUE_TYPE.EMPTY_VALUE);
      }

      if (this.maxLength == -1L || this.maxLength < length) {
         this.maxLength = length;
      }

      if ("null".equals(value)) {
         this.addVoidValueType(VoidValueType.VOID_VALUE_TYPE.NULL_VALUE);
      }

      return this.ready;
   }

   @Override
   public JSONObject toJSON() {
      JSONObject object = super.toJSON();
      if (object == null) {
         object = new JSONObject();
      }

      if (this.minLength != -1L) {
         object.put("min-len", this.minLength);
      }

      if (this.maxLength != -1L) {
         object.put("max-len", this.maxLength);
      }

      if (this.value != null || this.valueList != null && this.valueList.size() > 0) {
         if (this.valueList != null && this.valueList.size() > 0) {
            object.put("value", this.valueList);
         } else {
            object.put("value", this.value);
         }
      }

      if (this.operator != null && this.operator != OPERATOR.EQUALS) {
         object.put("operator", this.operator.name());
      }

      if (this.allowVoid != null) {
         object.put("allow.void", this.allowVoid);
      }

      if (this.voidValueTypeList != null && !this.voidValueTypeList.isEmpty() && !this.voidValueTypeList.equals(DEFAULT_VOID_VALUE_TYPE_LIST)) {
         object.put("void.value.list", this.voidValueTypeList);
      }

      return object;
   }

   @Override
   public Element toXML(Element grandParent, Document doc) {
      Element grandEle = super.toXML(grandParent, doc);
      if (this.minLength != -1L) {
         this.setAttribute(grandEle, doc, "min-len", Long.toString(this.minLength));
      }

      if (this.maxLength != -1L) {
         this.setAttribute(grandEle, doc, "max-len", Long.toString(this.maxLength));
      }

      if (this.value != null && !"attribute-policy".equalsIgnoreCase(grandParent.getTagName()) && this.valueList == null) {
         this.setAttribute(grandEle, doc, "value", this.value);
      }

      if (this.valueList != null && this.valueList.size() > 0) {
         Element parent = doc.createElement("literal-list");

         for (String val : this.valueList) {
            Element child = doc.createElement("literal");
            child.setAttribute("value", val);
            parent.appendChild(child);
         }

         grandEle.appendChild(parent);
      }

      if (this.operator != null && this.operator != OPERATOR.EQUALS && this.operator != OPERATOR.REGEX_MATCHES) {
         this.setAttribute(grandEle, doc, "operator", StringUtil.toLowerCase(this.operator.toString()));
      }

      return grandParent;
   }

   public void setOperator(OPERATOR operator) {
      this.operator = operator;
   }
}
