import { generate } from 'astring';
import { parse } from 'meriyah';
import { getSolutions } from './src/yt/solver/solvers.ts';

export function exportsFor(source: string): string {
    const solutions = getSolutions(parse(source).body);
    return ['sig', 'n'].map(kind => {
        if (!solutions[kind].length) throw Error('No solver');
        const functions = solutions[kind].map(solution => generate(solution)).join(',');
        return `_result.${kind}=function(INPUT){const values=new Set();for(const fn of [${functions}]){try{values.add(fn(INPUT));}catch(e){}}if(values.size!==1)throw Error('Missing or ambiguous solvers');return values.values().next().value;};`;
    }).join('');
}
