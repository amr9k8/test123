package com.zoho.waf.core.template;

import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.api.http.WAFAppHttpAPIComponent;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.template.error.TemplateErrorCode;
import com.zoho.waf.core.template.error.TemplateException;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.Range;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TemplateComponent extends WAFAppHttpAPIComponent {
   public static final String VALUE = "VALUE";
   private static final Logger LOGGER = Logger.getLogger(TemplateComponent.class.getName());
   private Range position;
   private TypeDefinition.TYPE type;
   private Template template;

   public TemplateComponent(WAFApp app, DataFormat data) throws TemplateException, RuleException, APIException {
      super(app, data);
      DataFormat ruleDataFormat = data.getFirstChildAsFormat("VALUE");
      if (ruleDataFormat != null) {
         super.initValueRule(ruleDataFormat);
      }
   }

   void setPosition(Range position, int indexTemplateSize) throws TemplateException {
      if (indexTemplateSize != 10 || (Integer)position.getLowerLimit() < 10 && (Integer)position.getUpperLimit() <= 10) {
         this.position = position;
      } else {
         LOGGER.log(Level.SEVERE, "If the range:{0} is above 10 then template size  has to be configured", position);
         throw new TemplateException(TemplateErrorCode.TEMPLATE_SIZE_NEEDED);
      }
   }

   public TypeDefinition.TYPE getType() {
      return this.type;
   }

   public Template getTemplate() {
      return this.template;
   }

   public Range getPosition() {
      return this.position;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat dataFormat = formatter.newInstance();
      if (super.getValueRule() != null) {
         dataFormat.putChildViaFormat("VALUE", super.getValueRule().getData(formatter));
      }

      return dataFormat;
   }
}
