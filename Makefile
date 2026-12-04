SABLE = quinas.sable
SABLECC = java -jar lib/sablecc.jar
SRC = src/quinas
BIN = bin

LEXER_DIR = $(BIN)/quinas/lexer
PARSER_DIR = $(BIN)/quinas/parser
TESTER = $(SRC)/testes/TesteParserEtapa3.java
TEST_DIR = tests/etapa4

D ?= sucesso
T ?= 01_soma_mult.qui
G ?= 00_primeiro_teste.qui

LEXER_OBJ = $(SRC)/lexer/lexer.dat
PARSER_OBJ = $(SRC)/parser/parser.dat

MAIN = $(SRC)/Main.java
DUMPER = $(SRC)/TreeDumper.java
PRINTER = $(SRC)/ASTPrinter.java
DISP = $(SRC)/ASTDisplay.java
SEMANTIC = $(wildcard $(SRC)/semantica/*.java)
GERACAO = $(wildcard $(SRC)/geracaoCodigo/*.java)

LOG = Tree.txt

all:
	$(SABLECC) $(SABLE) -d src
	mkdir -p $(BIN)
	javac -encoding UTF-8 -cp $(BIN) -d $(BIN) -sourcepath src $(MAIN) $(DUMPER) $(PRINTER) $(DISP) $(TESTER) $(SEMANTIC) $(GERACAO)
	mkdir -p $(LEXER_DIR) $(PARSER_DIR)
	cp $(LEXER_OBJ) $(LEXER_DIR)
	cp $(PARSER_OBJ) $(PARSER_DIR)

display:
	java -cp $(BIN) quinas.Main $(TEST_DIR)/$(D)/$(T)
	
tree:
	java -cp $(BIN) quinas.TreeDumper $(TEST_DIR)/$(D)/$(T) > $(LOG)

clean:
	rm -rf $(BIN) $(LOG)

semantica:
	java -cp $(BIN) quinas.semantica.SemanticaMain $(TEST_DIR)/$(D)/$(T) --tabela

gen:
	java -cp $(BIN) quinas.geracaoCodigo.GeracaoMain tests/etapa6/$(G) -o programa.c

cc:
	gcc -std=c11 -O2 programa.c -lm -o programa

compile: gen cc

re: clean all

.PHONY: all tree display clean semantica gen cc re