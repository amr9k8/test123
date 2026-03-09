package com.zoho.waf.core.template;

import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.template.error.TemplateErrorCode;
import com.zoho.waf.core.template.error.TemplateException;
import com.zoho.waf.util.StringOrPatternKeyMap;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.TreeSet;

public class KeyValueTemplate extends Template {
   private StringOrPatternKeyMap<String, TemplateComponent> keyValueMap;
   private TreeSet<String> mandatoryKeys;

   public KeyValueTemplate(WAFApp app, DataFormat dataFormat) throws TemplateException {
      super(dataFormat);
      this.initKeyValueMap(app, dataFormat.getAllChildAsFormat("KEY"));
   }

   private void initKeyValueMap(WAFApp app, Collection<DataFormat> components) throws TemplateException {
      if (components != null) {
         this.keyValueMap = new StringOrPatternKeyMap<>();

         for (DataFormat componentData : components) {
            TemplateComponent component;
            try {
               component = new TemplateComponent(app, componentData);
            } catch (RuleException | APIException var7) {
               throw new TemplateException(TemplateErrorCode.TEMPLATE_COMPONENT_INITIALIZATION_FAILED, var7);
            }

            if (component.isPattern()) {
               this.keyValueMap.put(component.getName(), component.getNamePattern(), component);
            } else {
               this.keyValueMap.put(component.getName(), component);
            }

            if (component.isMandatory()) {
               if (this.mandatoryKeys == null) {
                  this.mandatoryKeys = new TreeSet<>();
               }

               this.mandatoryKeys.add(component.getName());
            }
         }
      }
   }

   public TreeSet<String> getMandatoryKeys() {
      return this.mandatoryKeys;
   }

   public StringOrPatternKeyMap<String, TemplateComponent> getKeyValueMap() {
      return this.keyValueMap;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      if (this.keyValueMap != null) {
         Collection<DataFormat> components = new ArrayList<>();

         for (TemplateComponent component : this.keyValueMap.values()) {
            components.add(component.getData(formatter));
         }

         data.putChildViaFormat("KEY", components);
      }

      return data;
   }
}
