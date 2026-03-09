package com.adventnet.iam.security;

import com.zoho.security.util.TikaUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.w3c.dom.Element;

public class ContentTypeRule {
   private static final Logger LOGGER = Logger.getLogger(ContentTypeRule.class.getName());
   private final String name;
   private List<String> contentTypes;
   private List<String> types;
   private List<ContentTypeRule> extendedContentTypeRules;
   protected List<String> extendedRuleNames;

   protected ContentTypeRule(Element contentTypeEle) throws RuntimeException {
      this.name = contentTypeEle.getAttribute("name");
      if (SecurityUtil.isValid(contentTypeEle.getAttribute("extends"))) {
         this.extendedRuleNames = new ArrayList<>();

         for (String ruleName : contentTypeEle.getAttribute("extends").split(",")) {
            this.extendedRuleNames.add(ruleName.trim());
         }
      }

      try {
         for (Element valueElement : RuleSetParser.getChildNodesByTagName(contentTypeEle, "value")) {
            String value = valueElement.getTextContent();
            if (value.contains("/")) {
               this.addContentType(value);
            } else {
               this.addType(value);
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Invalid configuration at the <content-type> rule. Name: {0}", new Object[]{this.name});
         throw var6;
      }
   }

   public ContentTypeRule(String name) {
      this.name = name;
   }

   protected void initExtendedContentTypeRulesIfPresent(Map<String, ContentTypeRule> contentTypeRuleMap) throws RuntimeException {
      if (this.extendedRuleNames != null && contentTypeRuleMap != null) {
         for (String extendedRuleName : this.extendedRuleNames) {
            ContentTypeRule extendedRule = contentTypeRuleMap.get(extendedRuleName);
            if (extendedRule == null) {
               throw new RuntimeException(
                  "The content-type rule '" + this.name + "' extends the content-type rule '" + extendedRuleName + "' is not configured."
               );
            }

            this.addExtendedRules(extendedRule);
         }
      }
   }

   protected void validateConfigurationAgainstTika() throws RuntimeException {
      if (this.contentTypes != null) {
         for (String contentType : this.contentTypes) {
            if (!TikaUtil.isValidContentType(contentType)) {
               throw new RuntimeException("The content-type rule '" + this.name + "' contains the value '" + contentType + "' is not supported by tika.");
            }
         }
      }

      if (this.types != null) {
         for (String type : this.types) {
            if (!TikaUtil.isValidType(type)) {
               throw new RuntimeException("The content-type rule '" + this.name + "' contains the value '" + type + "' is not supported by tika.");
            }
         }
      }
   }

   public void addContentType(String contentType) {
      if (SecurityUtil.isValid(contentType)) {
         if (this.contentTypes == null) {
            this.contentTypes = new ArrayList<>();
         }

         this.contentTypes.add(contentType);
      }
   }

   public void addType(String type) throws RuntimeException {
      if (SecurityUtil.isValid(type)) {
         if (this.types == null) {
            this.types = new ArrayList<>();
         }

         this.types.add(type);
      }
   }

   public void addExtendedRules(ContentTypeRule contentTypeRule) {
      if (contentTypeRule != null) {
         if (this.extendedContentTypeRules == null) {
            this.extendedContentTypeRules = new ArrayList<>();
         }

         this.extendedContentTypeRules.add(contentTypeRule);
      }
   }

   public boolean contains(String contentType) {
      if (!SecurityUtil.isValid(contentType)) {
         return false;
      } else if (this.contentTypes != null && this.contentTypes.contains(contentType)) {
         return true;
      } else {
         if (this.types != null) {
            String type = contentType.substring(0, contentType.indexOf("/"));
            if (this.types.contains(type)) {
               return true;
            }
         }

         if (this.extendedContentTypeRules != null) {
            for (ContentTypeRule contentTypeRule : this.extendedContentTypeRules) {
               if (contentTypeRule.contains(contentType)) {
                  return true;
               }
            }
         }

         return false;
      }
   }

   public String getName() {
      return this.name;
   }

   public List<String> getContentTypes() {
      return this.contentTypes;
   }

   public List<String> getTypes() {
      return this.types;
   }

   public List<ContentTypeRule> getExtendedContentTypeRules() {
      return this.extendedContentTypeRules;
   }
}
