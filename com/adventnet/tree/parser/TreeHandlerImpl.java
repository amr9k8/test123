package com.adventnet.tree.parser;

import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.io.File;
import java.net.URL;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.logging.Logger;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;

public class TreeHandlerImpl implements TreeHandler {
   Logger logger = Logger.getLogger(this.getClass().getName());
   static HashMap treeDefinitionMap = new HashMap();
   ArrayList tablesInTree;
   DataObject treeDef;
   Row baseRow;
   Row tableInTree;
   ArrayList treeTypes;
   ArrayList treeIdentifierColumns;

   public ArrayList getTreeTypes() {
      return this.treeTypes;
   }

   public static DataObject getTreeDefinition(String treeType) {
      return (DataObject)treeDefinitionMap.get(treeType);
   }

   @Override
   public void handle_is_sibling_ordered(String data, Attributes meta) throws SAXException {
      this.logger.finer("in siblingordered ");
      this.baseRow.set("SIBLINGORDERED", new Boolean(data));
   }

   @Override
   public void handle_base_treenode_table(String data, Attributes meta) throws SAXException {
      this.logger.finer("in basetreenodetable ");
      this.baseRow.set("BASETREENODETABLE", data);
   }

   @Override
   public void start_table_in_tree(Attributes meta) throws SAXException {
      this.logger.finer("method beginning In Start_table_in_tree :");
      this.tableInTree = new Row("TablesInTree");
      this.tableInTree.set("TREETYPE", this.baseRow.get("TREETYPE"));
   }

   @Override
   public void end_table_in_tree() throws SAXException {
      this.logger.finer("method beginning In end_table_in_tree :");
      this.tablesInTree.add(this.tableInTree);
   }

   @Override
   public void handle_treenode_table(String data, Attributes meta) throws SAXException {
      this.logger.finer("method beginning In handle_treenode_table :");
      this.tableInTree.set("TREENODETABLE", data);
   }

   @Override
   public void start_tables_in_tree(Attributes meta) throws SAXException {
      this.logger.finer("method beginning In start_tables_in_treee :");
      this.tablesInTree = new ArrayList();
   }

   @Override
   public void start_tree_identifier_columns(Attributes meta) throws SAXException {
      this.logger.finer("method beginning In start_tree_identifier_columns :");
      this.treeIdentifierColumns = new ArrayList();
   }

   @Override
   public void end_tables_in_tree() throws SAXException {
      this.logger.finer("method beginning In end_tables_in_tree :");

      for (int i = 0; i < this.tablesInTree.size(); i++) {
         this.addRow(this.treeDef, (Row)this.tablesInTree.get(i));
      }
   }

   @Override
   public void end_tree_identifier_columns() throws SAXException {
      this.logger.finer("method beginning In end_tree_identifier_columns :");

      for (int i = 0; i < this.treeIdentifierColumns.size(); i++) {
         this.addRow(this.treeDef, (Row)this.treeIdentifierColumns.get(i));
      }
   }

   @Override
   public void handle_column_name(String data, Attributes meta) throws SAXException {
      this.logger.finer("method beginning In handle_column_name :");
      Row treeIdentifier = new Row("TreeIdentifierColumns");
      treeIdentifier.set("TREETYPE", this.baseRow.get("TREETYPE"));
      treeIdentifier.set("COLUMNNAME", data);
      this.treeIdentifierColumns.add(treeIdentifier);
   }

   @Override
   public void handle_tree_type(String data, Attributes meta) throws SAXException {
      this.logger.finer("method beginning In handle_tree_type :");
      this.baseRow.set("TREETYPE", data);
      this.treeTypes.add(data);
   }

   @Override
   public void handle_table_name(String data, Attributes meta) throws SAXException {
      this.logger.finer("method beginning In handle_table_name :");
      this.tableInTree.set("TABLENAME", data);
   }

   @Override
   public void handle_tree_info_table(String data, Attributes meta) throws SAXException {
      this.logger.finer("method beginning In handle_tree_finer_table :");
      this.baseRow.set("TREEINFOTABLE", data);
   }

   @Override
   public void start_tree_definition(Attributes meta) throws SAXException {
      try {
         this.logger.finer("method beginning In Start_tree_definition :");
         this.treeDef = DataAccess.constructDataObject();
      } catch (Exception var3) {
         var3.printStackTrace();
         throw new SAXException("Exception while constructDataObject()", var3);
      }

      this.baseRow = new Row("TreeDefinition");
      this.logger.finer("method ending In Start_tree_definition :");
   }

   @Override
   public void end_tree_definition() throws SAXException {
      try {
         this.logger.finer("In end_tree_definition :");
         this.addRow(this.treeDef, this.baseRow);
         treeDefinitionMap.put(this.baseRow.get("TREETYPE"), this.treeDef);
      } catch (Exception var2) {
         throw new SAXException("Exception while treeDefinitionMap.put)", var2);
      }
   }

   @Override
   public void start_tree_definitions(Attributes meta) throws SAXException {
      this.treeTypes = new ArrayList();
   }

   @Override
   public void end_tree_definitions() throws SAXException {
   }

   public static void main(String[] args) throws Exception {
      System.out.println("########### START ");
      String filePath = "./conf/tree-definition.xml";
      URL url = new URL(URLDecoder.decode(new File(filePath).toURI().toURL().toExternalForm(), "UTF-8"));
      TreeHandlerImpl impl = new TreeHandlerImpl();
      TreeParser parser = new TreeParser(impl, new TreeDefEntityResolverForTesting());
      parser.parse(url);
      DataObject def = getTreeDefinition(args[0]);
      System.out.println("tree def : " + def);
   }

   void addRow(DataObject doo, Row row) throws SAXException {
      try {
         doo.addRow(row);
      } catch (Exception var4) {
         throw new SAXException(var4);
      }
   }
}
