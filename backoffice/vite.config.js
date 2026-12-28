export default ({command})=>({base:command==='build'?'/staff/':'/',server:{proxy:{'/api':'http://127.0.0.1:8080'}}})
