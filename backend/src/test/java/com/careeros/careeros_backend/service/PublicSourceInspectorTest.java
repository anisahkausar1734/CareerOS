package com.careeros.careeros_backend.service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PublicSourceInspectorTest {
    static List<String> check(String path,String text)throws Exception{
        return PublicSourceInspector.inspect(PublicSourceInspector.candidate(path),text.getBytes(StandardCharsets.UTF_8));
    }
    @Test void petclinicStyleControllerRepositoryAndTestProduceSpecificPatterns() throws Exception {
        String controller="""
            @Controller
            class OwnerController {
                @GetMapping("/owners")
                String owners(@Valid Owner owner) {
                    if (owner == null) { throw new IllegalArgumentException("synthetic"); }
                    return "owner";
                }
            }
            """;
        List<String> web=check("src/main/java/demo/OwnerController.java",controller);
        assertTrue(web.containsAll(List.of("JAVA_IMPLEMENTATION","JAVA_WEB_HANDLER","JAVA_VALIDATION")),web.toString());
        var repository=check("src/main/java/demo/OwnerRepository.java","import org.springframework.data.repository.Repository; interface OwnerRepository extends Repository<Owner,Integer> { Owner save(Owner owner); }");
        assertTrue(repository.contains("JAVA_PERSISTENCE"));
        String test="@WebMvcTest class OwnerControllerTests { MockMvc mvc; @Test void works() { mvc.perform(get(\"/owners\")).andExpect(status().isOk()); } }";
        assertTrue(check("src/test/java/demo/OwnerControllerTests.java",test).containsAll(List.of("JAVA_TEST_ASSERTION","JAVA_WEB_TEST")));
    }
    @Test void pythonAndReactPatternsAreConditionalOnImplementationOrTestSyntax() throws Exception {
        String py="""
            from sklearn.model_selection import train_test_split
            def train(records):
                x_train, x_test = train_test_split(records)
                model.fit(x_train)
                result = accuracy_score(x_test, model.predict(x_test))
                return result
            """;
        assertTrue(check("src/train.py",py).containsAll(List.of("PY_IMPLEMENTATION","PY_ML_WORKFLOW","PY_EVALUATION")));
        assertTrue(check("tests/test_train.py","def test_boundary():\n    assert result == 3").contains("PY_TEST_ASSERTION"));
        String jsx="function App(){const state = useState(null); try { fetch('/sample'); } catch(e) { handle(e); } return <div>synthetic</div>;}";
        assertTrue(check("frontend/src/App.jsx",jsx).containsAll(List.of("JS_IMPLEMENTATION","JS_UI_STATE","JS_API_CALL","JS_ERROR_HANDLING")));
        assertTrue(check("frontend/src/App.test.tsx","test('synthetic',()=>{expect(result).toEqual(3);});").contains("JS_TEST_ASSERTION"));
    }
    @Test void commentsStringsRegexAndNestedTemplateDoNotFabricateEvidence() throws Exception {
        String java="// @Controller @GetMapping public String fake(){ return null; }\nclass Demo { String s=\"@Test assertEquals(1,2)\"; /* @Service public void fake(){} */ }";
        assertTrue(check("src/main/java/demo/Demo.java",java).isEmpty());
        String py="\"\"\"\ndef train():\n    model.fit(data)\n\"\"\"\n# def test_fake(): assert x\ndef run():\n    return 1";
        var python=check("src/main.py",py);assertEquals(List.of("PY_IMPLEMENTATION"),python);
        String js="function Demo(){const x = `ignored ${`fetch('secret')`} text`; const r = /useState\\(\\)/; /* fetch('/fake') */ return <div>fetch() useState()</div>;}";
        var result=check("src/Demo.jsx",js);assertEquals(List.of("JS_IMPLEMENTATION"),result);
        assertTrue(check("src/test/Demo.test.js","// test('fake',()=>expect(x).toEqual(y));\nconst text = \"test(x) expect(x).toEqual(y)\";").isEmpty());
    }
    @Test void emptyImplementationStubsDoNotEarnGenericImplementationSignal() throws Exception {
        assertFalse(check("src/main/java/demo/Stub.java","class Stub { public void placeholder(){} }").contains("JAVA_IMPLEMENTATION"));
        assertFalse(check("src/main.py","def placeholder():\n    pass").contains("PY_IMPLEMENTATION"));
        assertFalse(check("src/stub.js","function placeholder(){}").contains("JS_IMPLEMENTATION"));
    }
    @Test void unsupportedSensitiveAndOversizedPathsAreNotCandidates() throws Exception {
        for(String path:List.of(".env","src/main/java/demo/Credentials.java","src/config/secrets.js","src/../other.py","src/generated/Api.java","node_modules/demo.js","frontend/src/vendor/a.js","src/settings.py","src/testdata/fake.py","src/a.min.js","src/README.md","src/a.ipynb","src/main/resources/application.yml"))
            assertNull(PublicSourceInspector.candidate(path),path);
        assertThrows(Exception.class,()->PublicSourceInspector.inspect(PublicSourceInspector.candidate("src/main.py"),new byte[PublicSourceInspector.MAX_BYTES+1]));
        assertThrows(Exception.class,()->check("src/main/java/demo/Foo.java","class X { String s=\"unterminated; }"));
        assertThrows(Exception.class,()->check("src/main/java/demo/Foo.java","class X { "+(char)92+"u002f"+(char)92+"u002f public void fake(){} }"));
    }
    @Test void ordinaryNamedPackagesAndDjangoTestFilesAreRecognizedSafely() throws Exception {
        for(String path:List.of("catalog/views.py","library/models.py","locallibrary/urls.py","catalog/tests/test_views.py","catalog/tests.py","manage.py","calculator.py","src/custom_package/processor.py","modules/core/src/main/java/demo/Main.java","Main.java","packages/site/src/pages/Home.tsx","script.js"))
            assertNotNull(PublicSourceInspector.candidate(path),path);
        assertTrue(PublicSourceInspector.candidate("catalog/tests.py").test());
        for(String path:List.of("catalog/migrations/0001_initial.py","locallibrary/settings.py","catalog/credentials.py","venv/lib/site-packages/demo.py","pkg/env/data.py","catalog/__init__.py","pkg/vendor/x.py","packages/site/node_modules/demo.js","package/config/private.py","src/build/main.py","catalog/token.py"))
            assertNull(PublicSourceInspector.candidate(path),path);
    }
    @Test void djangoFrameworkCuesRequireActualDeclarationsOutsideLiterals() throws Exception {
        var model=check("catalog/models.py","""
            from django.db import models
            class FictionalBook(models.Model):
                title = models.CharField(max_length=80)
                def display(self):
                    return self.title
            """);
        assertTrue(model.containsAll(List.of("PY_DJANGO_MODEL","PY_IMPLEMENTATION")),model.toString());
        var view=check("catalog/views.py","""
            from django.shortcuts import render
            def index(request):
                books = FictionalBook.objects.all()
                return render(request, "fictional.html", {"books": books})
            """);
        assertTrue(view.containsAll(List.of("PY_DJANGO_VIEW","PY_WEB_HANDLER","PY_PERSISTENCE","PY_IMPLEMENTATION")),view.toString());
        assertTrue(check("catalog/urls.py","from django.urls import path\nurlpatterns = [path('fictional/', views.index)]").contains("PY_DJANGO_URLS"));
        var form=check("catalog/forms.py","""
            from django import forms
            from django.core.exceptions import ValidationError
            class FictionalForm(forms.Form):
                title = forms.CharField()
                def clean_title(self):
                    data = self.cleaned_data['title']
                    if not data:
                        raise ValidationError("fictional")
                    return data
            """);
        assertTrue(form.containsAll(List.of("PY_DJANGO_FORM","PY_DJANGO_VALIDATION","PY_VALIDATION")),form.toString());
        var tests=check("catalog/tests.py","""
            from django.test import TestCase
            class BookViewTest(TestCase):
                def test_list(self):
                    response = self.client.get('/fictional/')
                    self.assertEqual(response.status_code, 200)
            """);
        assertTrue(tests.containsAll(List.of("PY_TEST_ASSERTION","PY_DJANGO_TEST")),tests.toString());
        assertTrue(check("catalog/views.py","# from django.shortcuts import render\n# def index(request): return render(request, 'fictional')\npass").isEmpty());
        assertFalse(check("catalog/models.py","from django.db import models\nclass Empty(models.Model):\n    pass").contains("PY_DJANGO_MODEL"));
    }
    @Test void renamedAppImplementationQualifiesButDjangoLauncherAndScaffoldDoNot() throws Exception {
        var actual=check("student_portal/reading_room/handlers.py","""
            from django.shortcuts import render
            def my_handler(request):
                return render(request, "fictional", {"items": []})
            """);
        assertTrue(actual.containsAll(List.of("PY_IMPLEMENTATION","PY_DJANGO_VIEW")));
        var launcher=check("manage.py","""
            import os
            import sys
            def main():
                os.environ.setdefault("DJANGO_SETTINGS_MODULE", "fictional.settings")
                from django.core.management import execute_from_command_line
                execute_from_command_line(sys.argv)
            """);
        assertEquals(List.of("PY_ENTRY"),launcher);
        assertEquals(List.of("PY_ENTRY"),check("fictional/wsgi.py","from django.core.wsgi import get_wsgi_application\napplication = get_wsgi_application()"));
        assertTrue(check("renamed_app/views.py","from django.shortcuts import render\ndef placeholder(request):\n    pass").isEmpty());
    }

    @Test void fastApiMultilineRoutesSchemasModelsAndServicesProduceSpecificEvidence() throws Exception {
        var route=check("conduit/api/routes/articles.py","""
            from fastapi import APIRouter, Depends, HTTPException, Query
            from conduit.services.articles import ArticleService
            router = APIRouter()
            @router.get(
                "/fictional/articles",
                response_model=ArticleResponse,
            )
            async def list_articles(
                service: ArticleService = Depends(get_service),
                limit: int = Query(20, ge=1, le=50),
            ) -> ArticleResponse:
                if limit < 1:
                    raise HTTPException(status_code=400, detail="fictional")
                rows = await service.list_articles(limit)
                return ArticleResponse(items=rows)
            """);
        assertTrue(route.containsAll(List.of("PY_IMPLEMENTATION","PY_WEB_HANDLER","PY_FASTAPI_ROUTE",
            "PY_FASTAPI_DEPENDENCY","PY_VALIDATION","PY_ERROR_HANDLING")),route.toString());
        var schema=check("conduit/schemas/articles.py","""
            from pydantic import BaseModel, Field
            class ArticleCreate(BaseModel):
                title: str = Field(min_length=1, max_length=100)
                tags: list[str]
            """);
        assertTrue(schema.containsAll(List.of("PY_PYDANTIC_SCHEMA","PY_VALIDATION")),schema.toString());
        var model=check("conduit/models.py","""
            from sqlalchemy.orm import Mapped, mapped_column
            from sqlalchemy import String
            class Article(Base):
                id: Mapped[int] = mapped_column(primary_key=True)
                title: Mapped[str] = mapped_column(String(100))
            """);
        assertTrue(model.containsAll(List.of("PY_SQLALCHEMY_MODEL","PY_PERSISTENCE")),model.toString());
        var sqlmodel=check("conduit/data/models.py","""
            from sqlmodel import SQLModel, Field
            class Article(SQLModel, table=True):
                id: int | None = Field(default=None, primary_key=True)
                title: str
            """);
        assertTrue(sqlmodel.containsAll(List.of("PY_SQLALCHEMY_MODEL","PY_PERSISTENCE")),sqlmodel.toString());
        assertFalse(sqlmodel.contains("PY_IMPLEMENTATION"));
        assertFalse(schema.contains("PY_IMPLEMENTATION"));
        assertFalse(model.contains("PY_IMPLEMENTATION"));
        var service=check("conduit/services/articles.py","""
            from sqlalchemy import select
            class ArticleService:
                async def list_articles(
                    self,
                    limit: int,
                ):
                    result = await self.session.execute(select(Article).limit(limit))
                    return result.scalars().all()
            """);
        assertTrue(service.containsAll(List.of("PY_IMPLEMENTATION","PY_SERVICE","PY_PERSISTENCE")),service.toString());
        var test=check("conduit/tests/test_articles.py","""
            from fastapi.testclient import TestClient
            async def test_list(
                client: TestClient,
            ):
                response = client.get("/fictional/articles")
                assert response.status_code == 200
                assert response.json()["items"] is not None
            """);
        assertTrue(test.containsAll(List.of("PY_TEST_ASSERTION","PY_FASTAPI_TEST")),test.toString());
        assertEquals(PublicSourceInspector.Kind.WEB,PublicSourceInspector.candidate("conduit/api/routes/articles.py").kind());
        assertEquals(PublicSourceInspector.Kind.DATA,PublicSourceInspector.candidate("conduit/schemas/articles.py").kind());
        assertEquals(PublicSourceInspector.Kind.SERVICE,PublicSourceInspector.candidate("conduit/services/articles.py").kind());
    }

    @Test void fastApiImportsEmptyDeclarationsAndLiteralAssertionsDoNotCountAsImplemented() throws Exception {
        assertTrue(check("conduit/api/routes/placeholder.py","def placeholder(): return ...").isEmpty());
        assertTrue(check("conduit/api/routes/imports.py","from fastapi import APIRouter, Depends\nrouter = APIRouter()").isEmpty());
        assertTrue(check("conduit/api/routes/stub.py","""
            from fastapi import APIRouter, Depends
            router = APIRouter()
            @router.get(
                "/fictional",
            )
            async def placeholder(
                service = Depends(get_service),
            ):
                pass
            """).isEmpty());
        var unrelatedDecorator=check("conduit/api/routes/unrelated.py","""
            from fastapi import APIRouter
            router = APIRouter()
            @router.get("/fictional")
            def placeholder():
                pass
            def ordinary():
                return compute_result()
            """);
        assertTrue(unrelatedDecorator.contains("PY_IMPLEMENTATION"));
        assertFalse(unrelatedDecorator.contains("PY_WEB_HANDLER"));
        assertTrue(check("conduit/schemas/stubs.py","from pydantic import BaseModel\nclass Empty(BaseModel):\n    pass").isEmpty());
        assertTrue(check("conduit/models.py","from sqlalchemy import Column\nclass Empty(Base):\n    pass").isEmpty());
        assertTrue(check("conduit/tests/test_stubs.py","""
            import pytest
            # def test_false(): assert response.status_code == 200
            def test_placeholder():
                assert True
                assert 1 == 1
                text = "assert response.status_code == 200"
            assert response.status_code == 200
            """).isEmpty());
        assertTrue(check("conduit/tests/test_validation.py","""
            import pytest
            def test_invalid():
                with pytest.raises(ValueError):
                    parse_input()
            """).contains("PY_TEST_ASSERTION"));
        for(String path:List.of("conduit/config/token.py","conduit/private/schemas/user.py","packages/vendor/conduit/api/routes.py",
            "conduit/models/secret_table.py","conduit/settings.py","conduit/migrations/0001.py"))
            assertNull(PublicSourceInspector.candidate(path),path);
    }

    @Test void classicJavascriptSourcesAndPrototypeBodiesAreRecognizedWithoutMarkupOrVendorCredit()throws Exception{
        for(String path:List.of("js/game_manager.js","js/grid.js","javascript/app.js","scripts/game.js","public_site/scripts/input.js","game.js"))
            assertNotNull(PublicSourceInspector.candidate(path),path);
        for(String path:List.of("index.html","style/main.css","scripts/vendor/bundle.js","js/animframe_polyfill.js","js/polyfills/array.js","js/game.min.js","js/generated/game.js","js/credentials.js","scripts/config/keys.js","js/../game.js"))
            assertNull(PublicSourceInspector.candidate(path),path);
        assertTrue(check("js/game_manager.js","""
            function FictionalGame(size) {
                this.size = size;
                this.points = 0;
            }
            FictionalGame.prototype.step = function (direction) {
                this.points += direction;
                this.render.update(this.points);
            };
            """).contains("JS_IMPLEMENTATION"));
        assertTrue(check("scripts/game.js","var step = function (cell) { return cell.value + 1; };").contains("JS_IMPLEMENTATION"));
        assertTrue(check("js/application.js","window.requestAnimationFrame(function () { new FictionalGame(4); });").contains("JS_IMPLEMENTATION"));
        for(String body:List.of(
            "Grid.prototype.step = function(){}; window.dispatchEvent(event);",
            "Grid.prototype.step = function(){ return undefined; };",
            "Grid.prototype.step = function(){ /* this.points += 1; */ };",
            "Grid.prototype.step = function(){ const hint = \"this.points += 1;\"; };",
            "Grid.prototype.step = function(){ console.log('placeholder'); };",
            "Grid.prototype.step = function(){ throw new Error('not implemented'); };",
            "function placeholder(){}; window.dispatchEvent(event);",
            "// Grid.prototype.step = function(){ this.points += 1; };"))
            assertFalse(check("js/stub.js",body).contains("JS_IMPLEMENTATION"),body);
    }
}
