package com.rozetka.presentation.ui.moodle.quiz

/** Styles the question markup returned by the REST API, preserving its form fields. */
internal fun quizDocument(questions: String, colors: Map<String, String>): String {
    val variables = colors.entries.joinToString(";") { "--${it.key}:${it.value}" }
    return """
        <!doctype html><html lang="ru"><head>
        <meta name="viewport" content="width=device-width,initial-scale=1">
        <meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src https: data:; style-src 'unsafe-inline'; script-src 'none'; form-action 'none'">
        <style>
        :root{$variables;color-scheme:light dark}
        *{box-sizing:border-box}body{margin:0;padding:8px 16px 24px;background:var(--background);color:var(--onSurface);font:16px/1.55 system-ui,sans-serif;overflow-wrap:anywhere}
        .que{margin:0 0 16px;padding:20px;border-radius:28px;background:var(--surface);border:1px solid var(--outline)}
        .info{display:flex;align-items:center;gap:8px 12px;flex-wrap:wrap;margin-bottom:20px}
        .info .no{margin:0 auto 0 0;font-size:18px;line-height:1.4;font-weight:750;color:var(--onSurface)}
        .info .state,.info .grade{font-size:12px;line-height:1.4;color:var(--onVariant)}
        .info .state{padding:6px 10px;border-radius:20px;background:var(--surfaceHigh)}
        .que.answered .info .state{color:var(--onSecondary);background:var(--secondary)}
        .questionflag,.questionflagpostdata,.editquestion,.commentlink{display:none!important}
        .accesshide,.sr-only,.visually-hidden{position:absolute!important;width:1px!important;height:1px!important;padding:0!important;overflow:hidden!important;clip:rect(0,0,0,0)!important;white-space:nowrap!important}
        .qtext{font-size:17px;line-height:1.65;margin:0 0 20px}.qtext p:first-child{margin-top:0}.qtext p:last-child{margin-bottom:0}
        .prompt,.ablock>label{font-size:13px;color:var(--onVariant);margin-bottom:12px}
        fieldset{border:0;min-width:0;padding:0;margin:0}legend{font-size:13px;color:var(--onVariant);padding:0 0 12px}
        .answer .r0,.answer .r1{display:flex;gap:12px;align-items:center;position:relative;padding:16px;margin:8px 0;border:1px solid var(--outline);border-radius:20px;background:var(--surfaceHigh);transition:background .18s,border-color .18s}
        .answer .selected{background:var(--secondary);border-color:var(--primary);color:var(--onSecondary)}
        .answer .r0>label,.answer .r1>label,.answer .r0>.flex-fill,.answer .r1>.flex-fill{flex:1;cursor:pointer;margin:0}
        label p{margin:0}input[type=radio],input[type=checkbox]{appearance:none;-webkit-appearance:none;position:relative;flex:0 0 22px;width:22px;height:22px;margin:0 4px 0 0;border:2px solid var(--onVariant);background:transparent;vertical-align:middle;cursor:pointer}
        input[type=radio]{border-radius:50%}input[type=checkbox]{border-radius:6px}
        input:checked{border-color:var(--primary);background:var(--primary)}
        input[type=radio]:checked:after{content:'';position:absolute;inset:5px;border-radius:50%;background:var(--onPrimary)}
        input[type=checkbox]:checked:after{content:'';position:absolute;left:5px;top:1px;width:6px;height:11px;border:solid var(--onPrimary);border-width:0 2px 2px 0;transform:rotate(45deg)}
        input:focus-visible,select:focus-visible,textarea:focus-visible{outline:3px solid var(--primary);outline-offset:3px}
        input[type=text],input[type=number],textarea,select{font:inherit;color:var(--onSurface);background:var(--surfaceHigh);border:1px solid var(--outline);border-radius:16px;padding:14px;max-width:100%;min-height:52px}
        textarea{width:100%;min-height:150px}select{margin:6px 0}img,video,iframe{max-width:100%;height:auto;border-radius:12px}table{max-width:100%;border-collapse:collapse}td,th{padding:6px}
        a{color:var(--primary)}.feedback{padding:12px;border-radius:16px;background:var(--surfaceHigh);margin-top:12px}
        .formulation{background:transparent!important;color:inherit!important;padding:0!important;border:0!important}
        @media(min-width:760px){body{max-width:900px;margin:auto;padding:12px 24px 32px}.que{padding:28px}}
        @media(prefers-reduced-motion:reduce){*{transition:none!important}}
        </style></head><body><form id="quiz">$questions</form></body></html>
    """.trimIndent()
}

/** Read standard form values; no requests to Moodle pages or HTML scraping. */
internal val quizFormObserver = """
    (function(){
      const form=document.getElementById('quiz');
      function sync(){
        let answered=0;
        form.querySelectorAll('.que').forEach(function(question){
          const controls=Array.from(question.querySelectorAll('input:not([type=hidden]),textarea,select'))
            .filter(function(input){return !input.closest('.questionflag') && !input.disabled;});
          const hasAnswer=controls.some(function(input){
            return input.type==='radio'||input.type==='checkbox' ? input.checked : input.value.trim()!=='';
          });
          question.classList.toggle('answered',hasAnswer);
          if(hasAnswer)answered++;
          question.querySelectorAll('.answer .r0,.answer .r1').forEach(function(row){
            row.classList.toggle('selected',!!row.querySelector('input:checked'));
          });
          const status=question.querySelector('.info .state');
          if(status)status.textContent=hasAnswer?'Ответ выбран':'Пока нет ответа';
        });
        QuizForm.changed(JSON.stringify({answers:Array.from(new FormData(form).entries()),answered:answered}));
      }
      form.addEventListener('input',sync);form.addEventListener('change',sync);
      form.addEventListener('click',function(event){
        const row=event.target.closest('.answer .r0,.answer .r1');
        if(!row || event.target.closest('input,label,a,select,textarea'))return;
        const input=row.querySelector('input[type=radio],input[type=checkbox]');
        if(input && !input.disabled){input.click();sync();}
      });
      sync();
    })();
""".trimIndent()
