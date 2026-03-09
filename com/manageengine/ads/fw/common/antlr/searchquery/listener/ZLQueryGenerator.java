package com.manageengine.ads.fw.common.antlr.searchquery.listener;

import com.manageengine.ads.fw.common.antlr.searchquery.auto.SearchQueryBaseListener;
import com.manageengine.ads.fw.common.antlr.searchquery.auto.SearchQueryParser;
import com.manageengine.ads.fw.common.search.SearchDataFactory;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONObject;

public class ZLQueryGenerator extends SearchQueryBaseListener {
   private static final Logger LOGGER = Logger.getLogger(ZLQueryGenerator.class.getName());
   private static final String MESSAGE = "message";
   private static final String EVENT_ID = "eventid";
   private static final String LIKE = " like ";
   private static final String NOT_LIKE = " notcontains ";
   private static final String CONTAINS = "contains";
   private static final String NOT = "not";
   private static final String EQUALS = " = ";
   private static final String WS = " ";
   private static final Set<String> NUM_FIELDS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList("eventid")));
   private static final List<String> FIELDFORMAT_TIME_FIELDS = Arrays.asList(
      ObjectFactory.getServiceProperty("ads.zlogs.fieldformat.time.fields", "").split(",")
   );
   private static final List<String> FIELDFORMAT_SIZE_FIELDS = Arrays.asList(
      ObjectFactory.getServiceProperty("ads.zlogs.fieldformat.size.fields", "").split(",")
   );
   private static final Pattern LOCATE_FIELD_FORMAT = Pattern.compile("\\p{L}");
   protected StringBuilder query;
   protected boolean isFieldFormatQuery;

   public ZLQueryGenerator(StringBuilder query) {
      this.query = query;
   }

   @Override
   public void enterRangeCriteria(SearchQueryParser.RangeCriteriaContext ctx) {
      String key = ctx.rangeKey().getText();
      SearchQueryParser.RangeBoundContext lowerBoundContext = ctx.rangeBound(0);
      SearchQueryParser.RangeBoundContext upperBoundContext = ctx.rangeBound(1);
      String lowerBound;
      String upperBound;
      if (lowerBoundContext.NUMS() == null && lowerBoundContext.DOUBLE_QUOTED_VALUE() == null) {
         lowerBound = "\"" + lowerBoundContext.getText() + "\"";
         upperBound = "\"" + upperBoundContext.getText() + "\"";
      } else {
         lowerBound = lowerBoundContext.getText();
         upperBound = upperBoundContext.getText();
      }

      if (ctx.NOT_CONTAINS() == null) {
         this.query.append("( ");
         this.query.append(key.toLowerCase()).append(" >= ").append(lowerBound);
         this.query.append(" and ");
         this.query.append(key.toLowerCase()).append(" <= ").append(upperBound);
         this.query.append(" )");
      } else {
         this.query.append("( ");
         this.query.append(key.toLowerCase()).append(" <= ").append(lowerBound);
         this.query.append(" or ");
         this.query.append(key.toLowerCase()).append(" >= ").append(upperBound);
         this.query.append(" )");
      }
   }

   @Override
   public void enterKey(SearchQueryParser.KeyContext ctx) {
      this.query.append(ctx.getText().toLowerCase());
   }

   @Override
   public void enterComparator(SearchQueryParser.ComparatorContext ctx) {
      String value = ctx.getParent().getChild(2).getText();
      String key = ctx.getParent().getChild(0).getText().toLowerCase();
      this.isFieldFormatQuery = this.formFieldFormatQuery(value, ctx.getText(), key);
      if (!this.isFieldFormatQuery) {
         this.query.append(this.getComparator(value, ctx.getText(), key));
      }
   }

   @Override
   public void enterUnQuotedValue(SearchQueryParser.UnQuotedValueContext ctx) {
      if (!this.isFieldFormatQuery) {
         String del = NUM_FIELDS.contains(ctx.getParent().getParent().getChild(0).getText().toLowerCase()) ? "" : "\"";
         String key = ctx.getParent().getParent().getChild(0).getText();
         String comparator = ctx.getParent().getParent().getChild(1).getText();
         if (!"message".equals(key.toLowerCase())) {
            if (comparator.contains("contains")) {
               this.query.append(del).append("*").append(ctx.getText().toLowerCase()).append("*").append(del);
            } else {
               this.query.append(del).append(ctx.getText().toLowerCase()).append(del);
            }
         } else {
            this.query.append(del).append(ctx.getText()).append(del);
         }
      }
   }

   @Override
   public void enterQuotedValue(SearchQueryParser.QuotedValueContext ctx) {
      String key = ctx.getParent().getParent().getChild(0).getText();
      String comparator = ctx.getParent().getParent().getChild(1).getText();
      if (!this.isFieldFormatQuery) {
         if (!"message".equals(key.toLowerCase())) {
            if (comparator.contains("contains")) {
               StringBuilder value = new StringBuilder(ctx.getText().toLowerCase());
               value.insert(1, "*");
               value.insert(value.length() - 1, "*");
               this.query.append((CharSequence)value);
            } else {
               this.query.append(ctx.getText().toLowerCase());
            }
         } else {
            this.query.append(ctx.getText());
         }
      }
   }

   @Override
   public void enterOperator(SearchQueryParser.OperatorContext ctx) {
      this.query.append(ctx.getText());
   }

   @Override
   public void enterDefaultQuotedValue(SearchQueryParser.DefaultQuotedValueContext ctx) {
      String value = ctx.getText();
      this.query.append("message").append(" ").append(this.getComparator(value, " = ", "message")).append(" ").append(value);
   }

   @Override
   public void enterDefaultUnQuotedValue(SearchQueryParser.DefaultUnQuotedValueContext ctx) {
      String value = ctx.getText();
      this.query.append("message").append(" ").append(this.getComparator(value, " = ", "message")).append(" ").append("\"").append(ctx.getText()).append("\"");
   }

   @Override
   public void enterLeftPar(SearchQueryParser.LeftParContext ctx) {
      this.query.append(ctx.getText());
   }

   @Override
   public void enterRightPar(SearchQueryParser.RightParContext ctx) {
      this.query.append(ctx.getText());
   }

   private String getComparator(String value, String defaultComp, String key) {
      if (!"message".equals(key)) {
         if (!value.contains("*") && !value.contains("?") && !defaultComp.contains("contains")) {
            return defaultComp;
         } else {
            LOGGER.log(Level.FINE, "defaultComp.contains(\"!=\") = {0}", new Object[]{defaultComp.contains("!=")});
            return !defaultComp.contains("!=") && !defaultComp.contains("not") ? " like " : " notcontains ";
         }
      } else if (defaultComp.contains("contains")) {
         return defaultComp.contains("not") ? "!=" : "=";
      } else {
         return defaultComp;
      }
   }

   private boolean formFieldFormatQuery(String value, String defaultComp, String key) {
      if (defaultComp.equals("!=") || defaultComp.equals("=")) {
         JSONObject fieldFormatDetails = getFieldFormatDetails(key, value, true);
         if (fieldFormatDetails != null) {
            String unit = fieldFormatDetails.getString("unit");
            String lowerBound = "\"" + fieldFormatDetails.getString("lowerBound") + unit + "\"";
            String upperBound = "\"" + fieldFormatDetails.getString("upperBound") + unit + "\"";
            if (defaultComp.equals("!=")) {
               this.query.append(fieldFormatDetails.optBoolean("isSizeField") ? " <= " : " < ").append(lowerBound);
               this.query.append(" or ");
               this.query.append(key.toLowerCase()).append(" > ").append(upperBound);
            } else {
               this.query.append(fieldFormatDetails.optBoolean("isSizeField") ? " > " : " >= ").append(lowerBound);
               this.query.append(" and ");
               this.query.append(key.toLowerCase()).append(" <= ").append(upperBound);
            }

            return true;
         }
      }

      return false;
   }

   public static JSONObject getFieldFormatDetails(String key, String value, boolean includeRange) {
      boolean isTimeField = FIELDFORMAT_TIME_FIELDS.contains(key);
      boolean isSizeField = FIELDFORMAT_SIZE_FIELDS.contains(key);
      if (isTimeField || isSizeField) {
         JSONObject result = new JSONObject();
         value = value.replaceAll("\"", "");
         Matcher matcher = LOCATE_FIELD_FORMAT.matcher(value);
         if (matcher.find()) {
            String numValue = value.substring(0, matcher.start()).trim();
            numValue = new BigDecimal(numValue).stripTrailingZeros().toPlainString();
            String unit = value.substring(matcher.start());
            if (SearchDataFactory.BYTE_FIELDS.contains(key)) {
               unit = unit.toUpperCase();
            }

            if (includeRange) {
               String lowerVal = numValue;
               String upperVal = numValue;
               int decimalIndex = numValue.indexOf(".");
               if (decimalIndex > -1) {
                  String decimalVal = numValue.substring(decimalIndex + 1);
                  numValue = numValue + (decimalVal.length() == 0 ? "00" : (decimalVal.length() == 1 ? "0" : ""));
                  if (isSizeField) {
                     lowerVal = new BigDecimal(numValue)
                        .subtract(new BigDecimal(1.0 / Math.pow(10.0, decimalVal.length() <= 1 ? 2 : decimalVal.length()), new MathContext(1)))
                        .toPlainString();
                  }
               } else if (isSizeField) {
                  lowerVal = Long.parseLong(numValue) - 1L + ".99";
                  upperVal = numValue + ".00";
                  decimalIndex = 0;
               }

               String lowerBound = lowerVal + (decimalIndex > -1 ? (isSizeField ? "5" : "0") : ".000");
               String upperBound = upperVal + (decimalIndex > -1 ? (isSizeField ? "5" : "9") : ".009");
               result.put("lowerBound", lowerBound);
               result.put("upperBound", upperBound);
            }

            result.put("unit", unit);
            result.put("value", numValue);
            result.put("isTimeField", isTimeField);
            result.put("isSizeField", isSizeField);
            return result;
         }
      }

      return null;
   }
}
