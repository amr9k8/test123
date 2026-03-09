package com.zoho.waf.old.rule;

import com.zoho.waf.old.TYPE;
import com.zoho.waf.old.util.CommonUtil;
import com.zoho.waf.old.util.Range;
import com.zoho.waf.old.util.RangeUtil;
import com.zoho.waf.old.util.TypeDiscovery;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.XMLUtil;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class NumericRule extends ValueRule {
   private String rangeStr = null;
   private List<Range<?>> ranges = null;

   public NumericRule(Rule parent, Element element) {
      super(parent, element);
      this.rangeStr = XMLUtil.getAttribute(element, "range");
      if (this.rangeStr != null) {
         this.setRange(this.rangeStr);
         this.setOperator(OPERATOR.RANGE);
      }

      String value = this.getValue();
      OPERATOR operator = this.getOperator();
      if (operator != null && operator == OPERATOR.RANGE && CommonUtil.isValid(value)) {
         this.setRange(value);
      }
   }

   public void setRange(String range) {
      this.rangeStr = range;
      if (CommonUtil.isValid(range)) {
         String[] rangeVal = range.split(",");
         this.ranges = new ArrayList<>();

         for (int i = 0; i < rangeVal.length; i++) {
            this.ranges.add(RangeUtil.createRange(rangeVal[i], this.getTypeObject()));
         }
      }
   }

   public NumericRule(Rule parent, String name, Object value, TYPE type) {
      super(parent, name, value, type);
   }

   public List<Range<?>> getRanges() {
      return this.ranges;
   }

   @Override
   public void create() {
      super.create();
      this.resetValueList();
   }

   @Override
   public boolean update(Object value) {
      TYPE type = TypeDiscovery.getType(value);
      if (this.isUpgradableDataType(type)) {
         this.typeObject = type;
         this.type = StringUtil.toLowerCase(type.name());
      }

      return super.update(value);
   }

   private boolean isUpgradableDataType(TYPE type) {
      return this.isNumericDataType(type) && type.getPrecedence() > this.typeObject.getPrecedence();
   }

   private boolean isNumericDataType(TYPE type) {
      return type == TYPE.SHORT || type == TYPE.INT || type == TYPE.LONG || type == TYPE.FLOAT || type == TYPE.DOUBLE;
   }

   @Override
   public JSONObject toJSON() {
      JSONObject object = super.toJSON();
      if (object == null) {
         object = new JSONObject();
      }

      if (this.rangeStr != null) {
         object.put("range", this.rangeStr);
      }

      return object;
   }

   @Override
   public Element toXML(Element parent, Document doc) {
      Element parentEle = super.toXML(parent, doc);
      if (this.rangeStr != null) {
         parentEle.setAttribute("range", this.rangeStr);
      }

      return parent;
   }
}
