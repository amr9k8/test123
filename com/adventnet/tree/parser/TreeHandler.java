package com.adventnet.tree.parser;

import org.xml.sax.Attributes;
import org.xml.sax.SAXException;

public interface TreeHandler {
   void handle_is_sibling_ordered(String var1, Attributes var2) throws SAXException;

   void handle_base_treenode_table(String var1, Attributes var2) throws SAXException;

   void start_table_in_tree(Attributes var1) throws SAXException;

   void end_table_in_tree() throws SAXException;

   void handle_treenode_table(String var1, Attributes var2) throws SAXException;

   void start_tables_in_tree(Attributes var1) throws SAXException;

   void end_tables_in_tree() throws SAXException;

   void handle_tree_type(String var1, Attributes var2) throws SAXException;

   void handle_table_name(String var1, Attributes var2) throws SAXException;

   void handle_tree_info_table(String var1, Attributes var2) throws SAXException;

   void start_tree_definition(Attributes var1) throws SAXException;

   void end_tree_definition() throws SAXException;

   void start_tree_definitions(Attributes var1) throws SAXException;

   void end_tree_definitions() throws SAXException;

   void start_tree_identifier_columns(Attributes var1) throws SAXException;

   void end_tree_identifier_columns() throws SAXException;

   void handle_column_name(String var1, Attributes var2) throws SAXException;
}
