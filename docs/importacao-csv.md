# Importar lançamentos por CSV

Na tela **Novo lançamento**, toque em **Importar CSV** (canto superior direito) e escolha o arquivo.
O app mostra uma prévia antes de gravar: quantos lançamentos entram, o que já existe e será
ignorado, as contas/categorias que serão criadas e as linhas com erro. Nada é gravado até tocar
em **Importar**; a gravação é tudo ou nada.

Modelo pronto: [modelo-importacao.csv](modelo-importacao.csv).

## Colunas

A primeira linha é o cabeçalho. A ordem das colunas é livre e o nome é comparado sem acento,
maiúscula, espaço, hífen ou sublinhado (`Conta Débito` = `conta_debito`). Colunas extras são ignoradas.

| Coluna | Obrigatória | Formato |
|---|---|---|
| `data` | sim | `DD/MM/AAAA` (também `DD/MM/AA`, `AAAA-MM-DD`, `DD-MM-AAAA`, `DD.MM.AAAA`) |
| `valor` | sim | `1.234,56`, `1234,56`, `1234.56` ou `R$ 12`. Sinal negativo é ignorado: o sentido vem das contas |
| `natureza` | sim | `Renda`, `Despesa`, `Investimento` ou `Transferência` |
| `conta_debito` | sim | nome da conta de onde o valor **sai** |
| `conta_credito` | sim | nome da conta para onde o valor **vai** |
| `categoria` | sim, exceto Transferência | nome da categoria principal |
| `subcategoria` | não | nome da subcategoria (dentro da categoria) |
| `descricao` | não | texto livre |
| `competencia` | não | `MM/AAAA`; vazio = mês da data |
| `recorrente` | não | `Sim`/`Não`; vazio = Não |
| `escopo` | não | `Pessoal`/`Família`; vazio = Pessoal |

## Separador e codificação

- Separador `;` (padrão do Excel em português), `,` ou tabulação, detectado pelo cabeçalho.
- Campos com separador dentro vão entre aspas: `"Despesas, gerais"`.
- UTF-8 ou Windows-1252 (o "CSV" do Excel), os acentos funcionam nos dois.

## Contas e categorias que não existem

São **criadas automaticamente**, comparando nomes sem acento e maiúscula
(`cartao de credito` acha `Cartão de crédito`). A prévia lista tudo o que será criado.
O tipo de uma conta nova é deduzido pela natureza e pelo lado em que aparece:

| Natureza | Débito | Crédito |
|---|---|---|
| Despesa | Ativo | Despesa |
| Renda | Receita | Ativo |
| Investimento | Ativo | Ativo |
| Transferência | Ativo | Ativo |

Nome com "cartão" vira sempre Passivo. Se algum tipo sair errado, ajuste em **Contas**.

## Repetidos e erros

- Linha igual a um lançamento já gravado (mesma data, valor, descrição e contas) é ignorada,
  então importar o mesmo arquivo duas vezes não duplica.
- Linhas com erro não entram; a prévia mostra o número da linha e o motivo. As demais podem ser importadas.
