package com.manageengine.ads.fw.common.antlr.searchquery.auto;

import org.antlr.v4.runtime.tree.ParseTreeVisitor;

public interface SearchQueryVisitor<T> extends ParseTreeVisitor<T> {
   T visitQuery(SearchQueryParser.QueryContext var1);

   T visitExpression(SearchQueryParser.ExpressionContext var1);

   T visitRegCriteria(SearchQueryParser.RegCriteriaContext var1);

   T visitRangeCriteria(SearchQueryParser.RangeCriteriaContext var1);

   T visitRangeKey(SearchQueryParser.RangeKeyContext var1);

   T visitRangeBound(SearchQueryParser.RangeBoundContext var1);

   T visitOperator(SearchQueryParser.OperatorContext var1);

   T visitLeftPar(SearchQueryParser.LeftParContext var1);

   T visitRightPar(SearchQueryParser.RightParContext var1);

   T visitKey(SearchQueryParser.KeyContext var1);

   T visitComparator(SearchQueryParser.ComparatorContext var1);

   T visitValue(SearchQueryParser.ValueContext var1);

   T visitDefaultValue(SearchQueryParser.DefaultValueContext var1);

   T visitQuotedValue(SearchQueryParser.QuotedValueContext var1);

   T visitUnQuotedValue(SearchQueryParser.UnQuotedValueContext var1);

   T visitDefaultQuotedValue(SearchQueryParser.DefaultQuotedValueContext var1);

   T visitDefaultUnQuotedValue(SearchQueryParser.DefaultUnQuotedValueContext var1);
}
