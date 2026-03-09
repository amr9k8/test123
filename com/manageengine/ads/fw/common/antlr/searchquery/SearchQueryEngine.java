package com.manageengine.ads.fw.common.antlr.searchquery;

import com.manageengine.ads.fw.common.antlr.common.parser.SyntaxErrorListener;
import com.manageengine.ads.fw.common.antlr.searchquery.auto.SearchQueryBaseListener;
import com.manageengine.ads.fw.common.antlr.searchquery.auto.SearchQueryLexer;
import com.manageengine.ads.fw.common.antlr.searchquery.auto.SearchQueryParser;
import com.manageengine.ads.fw.common.antlr.searchquery.listener.AdvancedCriteriaGenerator;
import com.manageengine.ads.fw.common.antlr.searchquery.listener.ZLQueryGenerator;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.ParseTreeWalker;
import org.json.JSONObject;

public class SearchQueryEngine {
   private static String deploymentType;
   private static final Logger LOGGER = Logger.getLogger(SearchQueryEngine.class.getName());

   public static void setDeploymentType(String depType) {
      deploymentType = depType;
   }

   public static String translateToDSQuery(String query) throws Exception {
      LOGGER.log(Level.FINEST, "Query before translation:{0}", query);
      StringBuilder translatedQuery = new StringBuilder();
      SearchQueryBaseListener listener = (SearchQueryBaseListener)ObjectFactory.getInstance().getInstance("CUSTOM_ZL_QUERY_GENERATOR_IMPL", translatedQuery);
      if (listener == null) {
         listener = new ZLQueryGenerator(translatedQuery);
      }

      CharStream charStream = CharStreams.fromString(query);
      SearchQueryLexer lexer = new SearchQueryLexer(charStream);
      CommonTokenStream tokens = new CommonTokenStream(lexer);
      SearchQueryParser parser = new SearchQueryParser(tokens);
      SyntaxErrorListener errorListener = new SyntaxErrorListener();
      parser.addErrorListener(errorListener);
      ParseTree tree = parser.query();
      String syntaxErrors = errorListener.toString();
      if (!syntaxErrors.isEmpty()) {
         throw new Exception(syntaxErrors);
      } else {
         ParseTreeWalker.DEFAULT.walk(listener, tree);
         LOGGER.log(Level.FINEST, "Query after translation:{0}", translatedQuery.toString());
         return translatedQuery.toString();
      }
   }

   public static JSONObject translateToAdvancedCriteria(String query) throws Exception {
      LOGGER.log(Level.FINEST, "Query before convertion:{0}", query);
      JSONObject queryObject = new JSONObject();
      SearchQueryBaseListener listener = new AdvancedCriteriaGenerator(queryObject);
      CharStream charStream = CharStreams.fromString(query);
      SearchQueryLexer lexer = new SearchQueryLexer(charStream);
      CommonTokenStream tokens = new CommonTokenStream(lexer);
      SearchQueryParser parser = new SearchQueryParser(tokens);
      SyntaxErrorListener errorListener = new SyntaxErrorListener();
      parser.addErrorListener(errorListener);
      ParseTree tree = parser.query();
      String syntaxErrors = errorListener.toString();
      if (!syntaxErrors.isEmpty()) {
         throw new Exception(syntaxErrors);
      } else {
         ParseTreeWalker.DEFAULT.walk(listener, tree);
         LOGGER.log(Level.FINEST, "Query after convertion:{0}", queryObject.toString());
         return queryObject;
      }
   }
}
