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
        '{' varDecl* methodDecl* '}' #ClassStmt
    ;

varDecl
    : type name=ID ';' #VarDeclStmt
    | type name=ID #ParamDecl
    ;

type
    : baseType=('int' | 'boolean' | 'String' | 'void' | ID) isArray? #TypeStmt
    | 'int' '...' #VarArgs
    ;

isArray: '[' ']';

methodDecl locals[boolean isPublic=false, boolean isStatic = false]
    : ('public' {$isPublic=true;})? ('static' {$isStatic=true;})? returnType=type name=ID '(' (varDecl (',' varDecl)* (',' 'int' '...'? ID)?)? ')'
        '{' varDecl* stmt* returnStmt '}' #MethodDeclaration
    | ('public' {$isPublic=true;})? ('static' {$isStatic=true;}) 'void' name='main' '(' 'String' '[' ']'  mainArgName=ID ')'
        '{' varDecl* stmt* '}' #MainMethod
    ;

returnStmt
    : 'return' expr? ';'
    ;

stmt
    : '{' stmt* '}' #BlockStmt
    | 'if' '(' expr ')' stmt ('else' ('if' '(' expr ')' stmt | stmt))? #IfStmt
    | 'while' '(' condition=expr ')' block=stmt #WhileStmt
    | array=ID '[' index=expr ']' '=' value=expr ';' #ArrayAssign
    | returnStmt #Return
    | expr ';' #ExprStmt
    ;

expr
    : '(' expr ')' #ParenExpr
    | 'new' 'int' '[' arraySize=expr ']' #NewArray
    | 'new' className=ID '(' ')' #NewObject
    | array=expr '[' index=expr ']' #ArrayAccess
    | obj=expr '.' method=ID '(' (expr (',' expr)*)? ')' #MethodCall
    | array=expr '.' 'length' #LengthExpr
    | 'this' #ThisExpr
    | '!' expr #NotExpr
    | left=expr op=('*' | '/') right=expr #BinaryOp
    | left=expr op=('+' | '-') right=expr #BinaryOp
    | left=expr op=('<' | '>' | '<=' | '>=' | '==' | '!=') right=expr #BinaryOp
    | left=expr op='&&' right=expr #BinaryOp
    | left=expr op='||' right=expr #BinaryOp
    | target=expr '=' value=expr #AssignExpr
    | '[' (expr (',' expr)*)? ']' #ArrayExpr
    | intValue=INTEGER #IntegerLiteral
    | boolValue='true' #BooleanLiteral
    | boolValue='false' #BooleanLiteral
    | name=ID #VarRef
    ;
