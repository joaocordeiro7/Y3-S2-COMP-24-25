grammar Javamm;

@header {
    package pt.up.fe.comp2025;
}

INTEGER : [0]    | [1-9] [0-9]* ;
ID : [a-zA-Z_$][a-zA-Z0-9_$]* ;

WS : [ \t\n\r\f]+ -> skip ;
LINE_COMMENT : '//' ~[\r\n]* -> skip;
BLOCK_COMMENT : '/*' .*? '*/' -> skip;

program
    : importDecl* classDecl EOF
    ;

importDecl
    : 'import' packageName+=ID ('.' packageName+=ID)* ';' #ImportStmt
    ;

classDecl
    : 'class' className=ID ('extends' parentClass=ID)?
        '{' varDecl* methodDecl* '}'  #ClassStmt
    ;

varDecl
    : type name=ID ';'
    ;

type
    : 'int'  #Int
    | 'boolean' #Boolean
    | 'double' #Double
    | 'float' #Float
    | 'String' #String
    | 'void' #Void
    | ID #Id
    | 'int' '...' #VarArgs
    | 'int' '[' ']' #IntArray
    ;

methodDecl
    : ('public')? type ID '(' (param (',' param)* (',' 'int' '...'? ID)?)? ')'
        '{' varDecl* stmt* returnStmt '}'
    | ('public')? 'static' 'void' 'main' '(' 'String' '[' ']'  mainArgName=ID ')'
        '{' varDecl* stmt* '}'
    ;

param
    : type name=ID
    ;

returnStmt
    : 'return' expr? ';'
    ;

stmt
    : '{' stmt* '}' #BlockStmt
    | 'if' '(' expr ')' stmt ('else' ('if' '(' expr ')' stmt | stmt))? #IfStmt
    | 'while' '(' expr ')' stmt #WhileStmt
    | expr ';' #ExprStmt
    | ID '=' expr ';' #AssignStmt
    | ID '[' expr ']' '=' expr ';' #ArrayAssignStmt
    | returnStmt #ReturnStatement
    ;

expr
    : '(' expr ')' #ParenExpr
    | 'new' 'int' '[' expr ']' #NewArrayExpr
    | 'new' ID '(' ')' #NewObjectExpr
    | expr '[' expr ']' #ArrayAccessExpr
    | expr '.' ID '(' (expr (',' expr)*)? ')' #MethodCallExpr
    | expr '.' 'length' #LengthExpr
    | 'this' #ThisExpr
    | '!' expr #NotExpr
    | expr op=('*' | '/') expr #BinaryOp
    | expr op=('+' | '-') expr #BinaryOp
    | expr op=('<' | '>' | '<=' | '>=' | '==' | '!=') expr #BinaryOp
    | expr op='&&' expr #BinaryOp
    | expr op='||' expr #BinaryOp
    | expr '=' expr #AssignExpr
    | '[' (expr (',' expr)*)? ']' #ArrayExpr
    | value=INTEGER #IntegerLiteral
    | value='true' #BooleanLiteral
    | value='false' #BooleanLiteral
    | name=ID #VarRefExpr
    ;

