package com.adventnet.iam.security;

import com.zoho.waf.pii.PIIConstants.Category;
import com.zoho.waf.pii.PIIConstants.Sensitivity;
import com.zoho.waf.pii.detector.handler.MaskHandler;
import com.zoho.waf.pii.detector.handler.PIIHandler;
import com.zoho.waf.util.StringUtil;
import java.util.ArrayList;
import java.util.List;
import org.w3c.dom.Element;

public class PIIDetectorRule {
   private PIIHandler piiHandler = null;
   private List<Category> categoryList = null;
   private List<Sensitivity> sensitivityList = null;

   public PIIDetectorRule(Element classifier) {
      Element categoryElement = RuleSetParser.getFirstChildNodeByTagName(classifier, "categories");
      Element sensitivityElement = RuleSetParser.getFirstChildNodeByTagName(classifier, "sensitivities");

      for (Element catElement : RuleSetParser.getChildNodesByTagName(categoryElement, "category")) {
         this.categoryList = (List<Category>)(this.categoryList != null ? this.categoryList : new ArrayList<>());
         this.categoryList.add(Category.valueOf(StringUtil.toUpperCase(catElement.getAttribute("value"))));
      }

      for (Element sensElement : RuleSetParser.getChildNodesByTagName(sensitivityElement, "sensitivity")) {
         this.sensitivityList = (List<Sensitivity>)(this.sensitivityList != null ? this.sensitivityList : new ArrayList<>());
         this.sensitivityList.add(Sensitivity.valueOf(StringUtil.toUpperCase(sensElement.getAttribute("value"))));
      }

      this.setPiiHandler(new MaskHandler());
   }

   public List<Category> getCategoryList() {
      return this.categoryList;
   }

   public List<Sensitivity> getSensitivityList() {
      return this.sensitivityList;
   }

   public PIIHandler getPiiHandler() {
      return this.piiHandler;
   }

   public void setPiiHandler(PIIHandler localPiiHandler) {
      this.piiHandler = localPiiHandler;
   }
}
