package com.zoho.waf.core.template;

import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.template.error.TemplateErrorCode;
import com.zoho.waf.core.template.error.TemplateException;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.Range;
import com.zoho.waf.util.RangeUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;

public class IndexValueTemplate extends Template {
   private Map<Range, TemplateComponent> indexValueMap;
   private Rule homogenousArrayRule;
   private static final Logger LOGGER = Logger.getLogger(IndexValueTemplate.class.getName());

   public IndexValueTemplate(WAFApp app, DataFormat dataFormat) throws TemplateException {
      super(dataFormat);
      DataFormat ruleDataFormat = dataFormat.getFirstChildAsFormat("VALUE");
      if (ruleDataFormat == null) {
         this.initIndexValueMap(app, dataFormat.getAllChildAsFormat("INDEX"));
      }
   }

   private void initIndexValueMap(WAFApp app, Collection<DataFormat> components) throws TemplateException {
      if (components != null) {
         TemplateComponent component = null;
         this.indexValueMap = new HashMap<>();

         for (DataFormat componentData : components) {
            try {
               component = new TemplateComponent(app, componentData);
            } catch (RuleException | APIException var7) {
               throw new TemplateException(TemplateErrorCode.TEMPLATE_COMPONENT_INITIALIZATION_FAILED, var7);
            }

            component.setPosition(RangeUtil.createRange(component.getName(), TypeDefinition.TYPE.INT), super.getMaxSize());
            this.indexValueMap.put(component.getPosition(), component);
         }
      }
   }

   public Map<Range, TemplateComponent> getIndexMap() {
      return this.indexValueMap;
   }

   public Rule getHomogenousArrayRule() {
      return this.homogenousArrayRule;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      if (this.indexValueMap != null) {
         Collection<DataFormat> components = new ArrayList<>();

         for (TemplateComponent component : this.indexValueMap.values()) {
            components.add(component.getData(formatter));
         }

         data.putChildViaFormat("INDEX", components);
      }

      if (this.homogenousArrayRule != null) {
         data.put("VALUE", this.homogenousArrayRule);
      }

      return data;
   }
}
