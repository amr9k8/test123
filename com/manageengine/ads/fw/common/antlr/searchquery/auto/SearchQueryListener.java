package com.manageengine.ads.fw.common.antlr.searchquery.auto;

import org.antlr.v4.runtime.tree.ParseTreeListener;

public interface SearchQueryListener extends ParseTreeListener {
   void enterQuery(SearchQueryParser.QueryContext var1);

   void exitQuery(SearchQueryParser.QueryContext var1);

   void enterExpression(SearchQueryParser.ExpressionContext var1);

   void exitExpression(SearchQueryParser.ExpressionContext var1);

   void enterRegCriteria(SearchQueryParser.RegCriteriaContext var1);

   void exitRegCriteria(SearchQueryParser.RegCriteriaContext var1);

   void enterRangeCriteria(SearchQueryParser.RangeCriteriaContext var1);

   void exitRangeCriteria(SearchQueryParser.RangeCriteriaContext var1);

   void enterRangeKey(SearchQueryParser.RangeKeyContext var1);

   void exitRangeKey(SearchQueryParser.RangeKeyContext var1);

   void enterRangeBound(SearchQueryParser.RangeBoundContext var1);

   void exitRangeBound(SearchQueryParser.RangeBoundContext var1);

   void enterOperator(SearchQueryParser.OperatorContext var1);

   void exitOperator(SearchQueryParser.OperatorContext var1);

   void enterLeftPar(SearchQueryParser.LeftParContext var1);

   void exitLeftPar(SearchQueryParser.LeftParContext var1);

   void enterRightPar(SearchQueryParser.RightParContext var1);

   void exitRightPar(SearchQueryParser.RightParContext var1);

   void enterKey(SearchQueryParser.KeyContext var1);

   void exitKey(SearchQueryParser.KeyContext var1);

   void enterComparator(SearchQueryParser.ComparatorContext var1);

   void exitComparator(SearchQueryParser.ComparatorContext var1);

   void enterValue(SearchQueryParser.ValueContext var1);

   void exitValue(SearchQueryParser.ValueContext var1);

   void enterDefaultValue(SearchQueryParser.DefaultValueContext var1);

   void exitDefaultValue(SearchQueryParser.DefaultValueContext var1);

   void enterQuotedValue(SearchQueryParser.QuotedValueContext var1);

   void exitQuotedValue(SearchQueryParser.QuotedValueContext var1);

   void enterUnQuotedValue(SearchQueryParser.UnQuotedValueContext var1);

   void exitUnQuotedValue(SearchQueryParser.UnQuotedValueContext var1);

   void enterDefaultQuotedValue(SearchQueryParser.DefaultQuotedValueContext var1);

   void exitDefaultQuotedValue(SearchQueryParser.DefaultQuotedValueContext var1);

   void enterDefaultUnQuotedValue(SearchQueryParser.DefaultUnQuotedValueContext var1);

   void exitDefaultUnQuotedValue(SearchQueryParser.DefaultUnQuotedValueContext var1);
}
