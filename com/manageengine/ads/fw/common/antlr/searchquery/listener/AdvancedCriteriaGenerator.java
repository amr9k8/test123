package com.manageengine.ads.fw.common.antlr.searchquery.listener;

import com.manageengine.ads.fw.common.antlr.searchquery.auto.SearchQueryBaseListener;
import com.manageengine.ads.fw.common.antlr.searchquery.auto.SearchQueryParser;
import com.manageengine.ads.fw.common.antlr.searchquery.util.CriteriaBuilderUtil;
import com.manageengine.ads.fw.common.search.exception.CustomAntlrException;
import com.manageengine.ads.fw.common.search.exception.ErrorCode;
import org.antlr.v4.runtime.tree.ParseTree;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class AdvancedCriteriaGenerator extends SearchQueryBaseListener {
   private JSONObject queryObject;
   private JSONObject group;
   private JSONArray crit;
   private JSONObject criteria;

   public AdvancedCriteriaGenerator(JSONObject queryObject) {
      this.queryObject = queryObject;
      this.group = new JSONObject();
      this.crit = new JSONArray();
      this.criteria = new JSONObject();
   }

   @Override
   public void enterQuery(SearchQueryParser.QueryContext ctx) {
      try {
         this.queryObject.put("isArr", true);
         this.queryObject.put("logic", CriteriaBuilderUtil.EXPRESSION_OPERATOR_MAPPING.get("AND"));
         this.group.put("isArr", true);
         this.group.put("logic", CriteriaBuilderUtil.EXPRESSION_OPERATOR_MAPPING.get("AND"));
         this.criteria = new JSONObject();
         this.criteria.put("isArr", false);
      } catch (JSONException var3) {
         throw new CustomAntlrException(ErrorCode.A101, var3);
      }
   }

   @Override
   public void enterExpression(SearchQueryParser.ExpressionContext ctx) {
      try {
         Object[] x = ctx.getParent().children.toArray();

         for (int i = 0; i < x.length; i++) {
            ParseTree y = (ParseTree)x[i];
            String nodeValue = y.getText();
            if (nodeValue.equals(ctx.getText())) {
               for (int j = i - 1; j >= 0; j--) {
                  ParseTree z = (ParseTree)x[j];
                  if (CriteriaBuilderUtil.EXPRESSION_OPERATOR_MAPPING.containsKey(z.getText().toUpperCase().trim())) {
                     this.criteria.put("logic", CriteriaBuilderUtil.EXPRESSION_OPERATOR_MAPPING.get(z.getText().toUpperCase().trim()));
                     return;
                  }
               }
            }
         }
      } catch (JSONException var8) {
         throw new CustomAntlrException(ErrorCode.A101, var8);
      }
   }

   @Override
   public void enterRegCriteria(SearchQueryParser.RegCriteriaContext ctx) {
      try {
         SearchQueryParser.DefaultValueContext defaultValue = ctx.defaultValue();
         if (defaultValue == null) {
            String field = ctx.key().getText();
            String comparator = ctx.comparator().getText().trim();
            String value = ctx.value().getText().replaceAll("\"", "");
            boolean endsWith = value.startsWith("*");
            boolean startsWith = value.endsWith("*");
            boolean not = comparator.contains("!");
            if (startsWith && endsWith) {
               comparator = not ? "NOT_CONTAINS" : "CONTAINS";
               value = value.substring(1, value.length() - 1);
            } else if (startsWith) {
               comparator = not ? "NOT_STARTS" : "STARTS_WITH";
               value = value.substring(0, value.length() - 1);
            } else if (endsWith) {
               comparator = not ? "NOT_ENDS" : "ENDS_WITH";
               value = value.substring(1);
            } else if (comparator.contains("contains")) {
               comparator = comparator.contains("not") ? "NOT_CONTAINS" : "CONTAINS";
            }

            JSONObject title = new JSONObject();
            title.put("string", field);
            this.criteria.put("key", field.replace("*", ""));
            this.criteria.put("title", title);
            this.criteria.put("condi", CriteriaBuilderUtil.CONDITIONAL_OPERATOR_MAPPING.get(comparator));
            this.criteria.put("type", CriteriaBuilderUtil.getType(field));
            this.criteria.put("value", value);
         } else {
            JSONObject title = new JSONObject();
            title.put("string", "MESSAGE");
            this.criteria.put("key", "MESSAGE");
            this.criteria.put("title", title);
            this.criteria.put("condi", CriteriaBuilderUtil.CONDITIONAL_OPERATOR_MAPPING.get("CONTAINS"));
            this.criteria.put("type", CriteriaBuilderUtil.TYPE_OPERATOR_MAPPING.get("TEXT"));
            this.criteria.put("value", ctx.defaultValue().getText());
         }

         this.crit.put(this.criteria);
         this.criteria = new JSONObject();
         this.criteria.put("isArr", false);
      } catch (JSONException var10) {
         throw new CustomAntlrException(ErrorCode.A101, var10);
      }
   }

   @Override
   public void exitQuery(SearchQueryParser.QueryContext ctx) {
      try {
         this.group.put("crit", this.crit);
         this.queryObject.put("crit", new JSONArray().put(this.group));
      } catch (JSONException var3) {
         throw new CustomAntlrException(ErrorCode.A101, var3);
      }
   }
}
