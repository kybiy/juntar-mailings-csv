# Juntar Mailings CSV

App para Windows que junta vários arquivos CSV em um só, combinando as colunas pelo nome do cabeçalho, mesmo quando elas estão em ordem diferente.

> [!WARNING]
> **Projeto de uso pessoal.** Este app foi feito para a minha rotina e para os meus modelos de arquivo.
> Ele pode não servir para outros casos: os CSVs precisam ter cabeçalho na primeira linha e nomes de coluna equivalentes aos do arquivo-modelo.
> Ele é compartilhado como está, sem garantia nem suporte. Faça uma cópia dos seus arquivos e confira o resultado antes de usar.

## Baixar

**[Baixar a versão portátil 1.0.0 para Windows 64 bits (27 MB)](https://github.com/kybiy/juntar-mailings-csv/raw/downloads/JuntarMailings-portatil.zip)**

Não precisa instalar o app nem o Java. Extraia o ZIP inteiro em uma pasta e abra o `JuntarMailings.exe`, mantendo-o junto das pastas `app` e `runtime`. O app não tem assinatura digital, então o Windows pode mostrar um aviso na primeira abertura.

## Fotos

| Tema claro | Tema escuro |
|---|---|
| ![Juntar Mailings no tema claro](docs/tema-claro.png) | ![Juntar Mailings no tema escuro](docs/tema-escuro.png) |

*Os dados das fotos são fictícios.*

## Como usar

1. Clique em **Adicionar CSVs** ou **Adicionar pasta**, ou arraste os arquivos para a janela.
2. Em **Modelo das colunas**, escolha qual dos arquivos define as colunas do resultado.
3. Em **Salvar resultado em**, confirme ou escolha o destino.
4. Clique em **Juntar mailings** e confira o quadro **Andamento**.

## O que ele faz

- Compara os cabeçalhos ignorando maiúsculas e acentos (`Código` e `CODIGO` são a mesma coluna).
- Coluna do modelo que falta em um arquivo fica vazia; coluna que não existe no modelo é ignorada. Os dois casos aparecem no andamento.
- Aceita ponto e vírgula, vírgula ou tabulação, em UTF-8, UTF-16 ou Windows-1252.
- Salva em UTF-8 com BOM, para o Excel mostrar os acentos, com o separador do arquivo-modelo.
- Não altera os arquivos de entrada e não remove linhas repetidas.

O arquivo-modelo não pode ter cabeçalhos vazios ou duplicados.

## Versão portátil (Windows 64 bits)

A versão portátil inclui o Java, então o PC que vai usar o app não precisa ter nada instalado. Para gerá-la:

```powershell
powershell -ExecutionPolicy Bypass -File gerar-portatil.ps1
```

O resultado é o arquivo `dist/JuntarMailings-portatil.zip`. No outro PC, extraia o ZIP inteiro em uma pasta e abra o `JuntarMailings.exe`, mantendo-o junto das pastas `app` e `runtime`.

## Desenvolvimento

Java 17 ou superior (com `jpackage` para a versão portátil), Maven, Swing, [FlatLaf](https://www.formdev.com/flatlaf/) e [Apache Commons CSV](https://commons.apache.org/proper/commons-csv/). O script também encontra o Maven que vem com o NetBeans.
