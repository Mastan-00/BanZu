Coding Standards:
We follow the Code Conventions for the Java Programming Language (Oracle, 1999) for
naming and layout: PascalCase classes, camelCase methods and variables, UPPER_CASE
constants, 4 spaces per indent, one statement per line and Javadoc comments.
One difference: we allow lines longer than its 80 characters.
https://www.oracle.com/java/technologies/javase/codeconventions-contents.html

On top of that the team checks these rules in every review:
1. Meaningful names - functions are verbs, classes are nouns. 
2. Small functions
3. No magic numbers, limits are constants
4. if/for nested no more than 2 levels
5. every class and public method has a Javadoc comment
6. No commented out code.

Git Process Rules: 
1. Never commit directly to main
2. One branch per feature: feature/<name>
3. Commit messages start with a verb (ie. Add, Fix, ect.)
4. Commits merged into main only through a reviewed PR
