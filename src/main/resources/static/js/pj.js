document.addEventListener('DOMContentLoaded', () => {
    const form = document.getElementById('pj-form');
    if (!form) return;
    const output = document.getElementById('pj-preview');
    const inputs = [...form.querySelectorAll('[data-money]')];
    const currency = new Intl.NumberFormat('pt-BR', {style: 'currency', currency: 'BRL'});
    function cents(raw) {
        let value = raw.trim();
        if (!value) return 0;
        if (!/^(?:(?:\d+|\d{1,3}(?:\.\d{3})+)(?:,\d{1,2})?|\d+\.\d{1,2})$/.test(value)) return NaN;
        if (value.includes(',') || /^\d{1,3}(?:\.\d{3})+$/.test(value)) value = value.replaceAll('.', '').replace(',', '.');
        const [whole, fraction = ''] = value.split('.');
        return Number(whole) * 100 + Number(fraction.padEnd(2, '0'));
    }
    function update() {
        const amounts = inputs.map(input => {
            const value = cents(input.value);
            input.setCustomValidity(Number.isFinite(value) && value <= 99999999999999 ? '' : 'Use um valor válido com até duas casas decimais (ex.: 1.234,56).');
            return value;
        });
        const profit = amounts[0] - amounts.slice(1).reduce((sum, value) => sum + value, 0);
        output.textContent = Number.isFinite(profit) ? currency.format(profit / 100) : 'Confira os valores';
        output.classList.toggle('pj-negative', profit < 0);
    }
    inputs.forEach(input => input.addEventListener('input', update));
    const month = document.getElementById('pj-month');
    month.addEventListener('change', () => {
        const url = new URL(document.getElementById('pj-load-month').href);
        url.searchParams.set('month', month.value);
        document.getElementById('pj-load-month').href = url.toString();
    });
    update();
});
