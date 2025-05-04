grammar Javamm;

@header {
    package pt.up.fe.comp2025;
}

// Data types tokens
VOID : 'void';
INT : 'int';
BOOLEAN : 'boolean';
STRING : 'String';

// Method tokens
RETURN : 'return';
LENGTH : 'length';

// Object Oriented tokens
CLASS : 'class';
EXTENDS : 'extends';
PUBLIC : 'public';
PRIVATE : 'private';
STATIC : 'static';
IMPORT : 'import';
NEW : 'new';
THIS : 'this';

// Control flow
IF : 'if';
ELSE : 'else';
WHILE : 'while';

// Generic tokens
INTEGER : [0] | [1-9] [0-9]* ;
ID : [a-zA-Z_$][a-zA-Z0-9_$]* ;

// Tokens to skip
WS : [ \t\n\r\f]+ -> skip ;
LINE_COMMENT : '//' ~[\r\n]* -> skip;
BLOCK_COMMENT : '/*' .*? '*/' -> skip;

program
    : importDecl* classDecl EOF
    ;

importDecl locals[boolean isWildCard=false]
    : IMPORT packageName+=ID ('.' packageName+=ID)* ({$isWildCard=true;} '.*')? ';'
    ;

classDecl
    : CLASS className=ID (EXTENDS parentClass=ID)? '{' (varDecl | methodDecl)* '}'
    ;

returnStmt
    : RETURN expr? ';'
    ;

paramDecl
    : type name=ID
    ;

varDecl
    : type name=ID '=' value=expr ';' #AssignStmt
    | type name=ID ';' #VarDeclStmt
    ;

type locals[boolean isArray=false]
    : baseType=(INT | BOOLEAN | STRING | VOID | ID) ('[' ']' {$isArray=true;})? #TypeStmt
    | INT '...' #VarArgs
    ;

methodDecl locals[boolean isPublic=false, boolean isStatic = false, boolean isVarargs=false]
    : (PUBLIC {$isPublic=true;})? (STATIC {$isStatic=true;}) VOID name='main'
        '(' STRING '[' ']' mainArgName=ID ')' '{' (varDecl | stmt)* '}' #MainMethod

    | (PUBLIC {$isPublic=true;} | PRIVATE)? (STATIC {$isStatic=true;})? VOID name=ID
        '(' (paramDecl (',' paramDecl)*)? (',' INT '...' ID {$isVarargs=true;})? ')'
        '{' (varDecl | stmt)* '}' #VoidMethod

    | (PUBLIC {$isPublic=true;} | PRIVATE)? (STATIC {$isStatic=true;})? returnType=type name=ID
        '(' (paramDecl (',' paramDecl)*)? (',' INT '...' ID {$isVarargs=true;})? ')'
        '{' (varDecl | stmt)* returnStmt '}' #MethodDeclaration
    ;

stmt
    : '{' stmt* '}' #BlockStmt
    | IF '(' expr ')' stmt (ELSE (IF '(' expr ')' stmt | stmt))? #IfStmt
    | WHILE '(' condition=expr ')' block=stmt #WhileStmt
    | array=ID '[' index=expr ']' '=' value=expr ';' #ArrayAssign
    | varDecl #BlockVarDecl
    | returnStmt #BlockReturn
    | expr ';' #ExprStmt
    ;

expr
    : '(' expr ')' #ParenExpr
    | NEW INT '[' arraySize=expr ']' #NewArray
    | NEW className=ID '(' (expr (',' expr)*)? ')' #NewObject
    | array=expr '[' index=expr ']' #ArrayAccess
    | obj=expr '.' method=ID '(' (expr (',' expr)*)? ')' #MethodCall
    | array=expr '.' LENGTH #LengthExpr
    | THIS #ThisExpr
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
