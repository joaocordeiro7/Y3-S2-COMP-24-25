grammar Javamm;

@header {
    package pt.up.fe.comp2025;
}

INTEGER : [0] | [1-9] [0-9]* ;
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
    : type name=ID ';' #VarDeclStmt
    | type name=ID #ParamDeclStmt
    ;

type
    : baseType=('int' | 'boolean' | 'double' | 'float' | 'String' | 'void' | ID) isArray? #TypeStmt
    | 'int' '...' #VarArgs
    ;

isArray: '[' ']';

methodDecl
    : ('public')? returnType=type name=ID '(' (varDecl (',' varDecl)* (',' 'int' '...'? ID)?)? ')'
        '{' varDecl* stmt* returnStmt '}' #MethodDeclaration
    | ('public')? 'static' 'void' name='main' '(' 'String' '[' ']'  mainArgName=ID ')'
        '{' varDecl* stmt* '}' #MainMethodDecl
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
    | 'new' className=ID '(' ')' #NewObjectExpr
    | array=expr '[' index=expr ']' #ArrayAccessExpr
    | obj=expr '.' method=ID '(' (expr (',' expr)*)? ')' #MethodCallExpr
    | array=expr '.' 'length' #LengthExpr
    | 'this' #ThisExpr
    | '!' expr #NotExpr
    | left=expr op=('*' | '/') right=expr #BinaryOp
    | left=expr op=('+' | '-') right=expr #BinaryOp
    | left=expr op=('<' | '>' | '<=' | '>=' | '==' | '!=') right=expr #BinaryOp
    | left=expr op='&&' right=expr #BinaryOp
    | left=expr op='||' right=expr #BinaryOp
    | target=expr '=' value=expr #AssignExpr
    | '[' (elements+=expr (',' elements+=expr)*)? ']' #ArrayExpr
    | intValue=INTEGER #IntegerLiteral
    | boolValue='true' #BooleanLiteral
    | boolValue='false' #BooleanLiteral
    | name=ID #VarRefExpr
    ;
